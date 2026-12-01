"""Rebuild the supplied handoff cohort in a fresh, isolated M4 classroom database."""

import argparse
import re
from collections import Counter, defaultdict
from pathlib import Path
from urllib.parse import urlsplit

from openpyxl import load_workbook
from smoke_m4 import Client, approve_nomination, arrive, prelim, workbook_value

HEADERS = ("录取证书编号", "姓名", "录取专业", "网上报道登录码")
NOTICE = re.compile(r"([MB])202410008([0-9]{6})[0-9]{3}")
CODE = re.compile(r"[A-Z][0-9]{5}")
BATCH = "2024"
DOCTOR_GROUP = "课堂博士组"
SOURCE = "课堂名单重建示例（非正式招生或学籍记录）"


def read_rows(path):
    book = load_workbook(path, read_only=True, keep_links=False)
    groups = {}
    try:
        if book.sheetnames != ["新生移交名单"]:
            raise ValueError("工作簿应只有一个名为「新生移交名单」的工作表")
        rows = iter(book.active.values)
        if next(rows, ()) != HEADERS:
            raise ValueError("表头与四列移交格式不符")
        records = []
        for i, row in enumerate(rows, 2):
            if not any(v is not None for v in row):
                continue
            if len(row) != 4 or not all(isinstance(v, str) and v == v.strip() and v for v in row):
                raise ValueError(f"第 {i} 行必须是四个非空文本值，不能用前后空格代替内容")
            notice, name, major, code = row
            match = NOTICE.fullmatch(notice)
            if not match or not CODE.fullmatch(code) or len(name) > 32 or len(major) > 100 or any(v.startswith('=') for v in row):
                raise ValueError(f"第 {i} 行编号、登录码或文本格式不符合本课堂批次")
            level, major_code = match.groups()
            if major_code in groups and groups[major_code] != major:
                raise ValueError(f"第 {i} 行专业代码与同批名称不一致")
            groups[major_code] = major
            records.append((notice, name, major, code, "MASTER" if level == "M" else "DOCTOR", major_code))
        if not records or any(len({row[i] for row in records}) != len(records) for i in (0, 3)):
            raise ValueError("名单为空，或证书编号／登录码重复")
        return records
    finally:
        book.close()


def prepare_catalog(client, level, major_code, major, count, tutor_name=None):
    category, plan = ("MASTER_FIRST", "MASTER") if level == "MASTER" else ("DOCTORAL_GENERAL", DOCTOR_GROUP)
    base = dict(admissionYear=2024, majorCode=major_code, education=level, degree="ACADEMIC", studyMode="FULL_TIME")
    tutor = tutor_name or f"M4-DEMO-{level}-{major_code}"
    source_no = f"M4-XLSX-{level}-{major_code}"
    qualifier = client.post("/qualifications/import", dict(base, sourceNo=source_no, sourceVersion=1,
        tutorId=tutor, academicTitle="教授", status="VALID", postGrade=1))
    catalog = client.post("/catalogs", dict(base, entryCode=f"M4-XLSX-{level}-{major_code}", majorName=major, plannedQuota=count))
    for decision in ("SUBMIT", "PRECHECK", "APPROVE"):
        client.post(f"/catalogs/{catalog}/actions", {"action": decision, "sourceRef": SOURCE})
    client.post(f"/catalogs/{catalog}/publish", {"qualificationIds": [qualifier]})
    client.post("/admission-plans", {"catalogEntryId": catalog, "planGroup": plan, "capacity": count, "sourceRef": SOURCE})
    rule = client.post("/admission-rules", {"catalogEntryId": catalog, "category": category, "sourceRef": SOURCE,
        "parameters": {"initialWeight": 0.5 if level == "MASTER" else 0, "maxInitial": 500 if level == "MASTER" else None,
                       "maxAssessment": 100, "minimumAssessment": 60, "tieBreak": "RETEST" if level == "MASTER" else "NONE"}})
    client.post(f"/admission-rules/{rule}/approve")
    condition = None
    if level == "DOCTOR":
        condition = client.post("/doctoral/conditions", {"catalogEntryId": catalog, "minimum": 60, "maxShortlist": count,
            "sourceRef": SOURCE})
        client.post(f"/doctoral/conditions/{condition}/confirm")
    return catalog, category, plan, condition, tutor


def prepare_candidate(client, notice, candidate, name, setup):
    catalog, category, plan, condition, tutor = setup
    info = {"catalogEntryId": catalog, "sourceApplicationNo": f"M4-XLSX-{notice}", "candidateId": candidate, "materialVersion": 1}
    if category == "MASTER_FIRST":
        app = client.post("/master/applications/import", dict(info, category=category, materialRef=f"{name}的复试名单及资格材料",
            submittedMaterials=[
                {"type": "RETEST_APPLICATION", "description": f"{name}提交的复试申请表。"},
                {"type": "IDENTITY_PROOF", "description": f"{name}提交的身份核验材料。"},
                {"type": "ENROLLMENT_PROOF", "description": f"{name}提交的学籍证明。"},
            ]))
        base = f"/master/applications/{app}"
        client.post(base + "/eligibility", {"status": "PASSED", "note": SOURCE})
        client.post(base + "/scores", {"expectedVersion": 0, "initialScore": 350, "initialScoreRef": SOURCE,
            "retestScore": 85, "result": "QUALIFIED"})
    else:
        app = client.post("/doctoral/applications/import", dict(info, tutorId=tutor, planGroup=plan,
            materials=[{"code": "报名信息", "type": "报名信息", "ref": f"{name}提交的博士招生报名材料。"}]))
        base = f"/doctoral/applications/{app}"
        review = client.post(base + "/material-review", {"materialVersion": 1, "result": "PASSED", "score": 85, "evidence": SOURCE})
        client.post(base + "/shortlist", {"reviewId": review, "ruleId": condition, "shortlisted": True,
            "conditionsMet": True, "evidence": SOURCE})
        client.post(base + "/assessments", {"reviewId": review, "expectedVersion": 0, "result": "QUALIFIED", "schemeRef": SOURCE,
            "components": [{"code": "PANEL", "score": 85, "maxScore": 100}]})
    return app


def populate(client, records, first_tutor_name=None):
    paths = ("/qualifications", "/catalogs", "/master/applications", "/doctoral/applications",
             "/admissions", "/handoff-batches")
    if any(client.get(path) for path in paths):
        raise ValueError("目标已有业务记录。请使用新建的隔离课堂库")
    groups = defaultdict(list)
    counts = Counter((level, name) for _, name, _, _, level, _ in records)
    candidates_by_notice = {}
    for i, (notice, name, major, code, level, major_code) in enumerate(records, 1):
        suffix = f"（{i:03d}）"
        candidate = name if counts[level, name] == 1 else name[:32 - len(suffix)] + suffix
        candidates_by_notice[notice] = (level, candidate)
        groups[level, major_code].append((notice, candidate, name))
    if len(set(candidates_by_notice.values())) != len(records):
        raise ValueError("同名人员的课堂标识无法区分，请先核对名单")
    majors = {r[5]: r[2] for r in records}
    ids = {}
    for index, ((level, major_code), candidates) in enumerate(groups.items()):
        setup = prepare_catalog(client, level, major_code, majors[major_code], len(candidates),
                                first_tutor_name if index == 0 else None)
        catalog, category, plan, *_ = setup
        for notice, candidate, name in candidates:
            prepare_candidate(client, notice, candidate, name, setup)
        client.post("/nomination-runs", {"catalogEntryId": catalog, "category": category, "planGroup": plan})
        nominations = {row["candidate_id"]: row["nomination_id"] for row in client.get(f"/nominations/{level}")
                       if row["current_nomination"] and row["decision"] == "NOMINATED"}
        for notice, candidate, _ in candidates:
            ids[notice] = nominations[candidate]
            approve_nomination(client, level, ids[notice])
    for notice, name, major, code, level, _ in records:
        admission = client.post("/admissions/import", {"level": level, "nominationId": ids[notice],
            "sourceAdmissionNo": f"M4-XLSX-{notice}", "listBatchNo": f"M4-XLSX-{BATCH}", "version": 1,
            "status": "CONFIRMED", "candidateName": name, "noticeNo": notice, "sourceRef": SOURCE,
            "sourceConfirmedAt": "2024-06-18T09:00:00"})
        if (admission["admission_major"] != major or admission["candidate_name"] != name
                or admission["candidate_id"] != candidates_by_notice[notice][1]):
            raise ValueError("正式录取与申请或已发布目录不一致")
        arrived = arrive(client, admission)
        prelim(client, arrived)
        client.call(f"/api/m4/admissions/{admission['record_id']}/online-checkin-code", {"code": code}, method="PUT")
    handoff = client.post("/handoff-batches")
    batch = handoff["batch"]["handoff_id"]
    if handoff["exclusions"] or projection(handoff["members"]) != [r[:4] for r in records]:
        raise ValueError("移交预览与工作簿不一致，未冻结")
    client.post(f"/handoff-batches/{batch}/freeze")
    return batch


def projection(rows):
    return [(r["notice_no"], r["candidate_name"], r["admission_major"], r["online_code"]) for r in rows]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("url", help="新建隔离课堂库对应的后端地址，例如 http://127.0.0.1:18080")
    parser.add_argument("workbook", type=Path)
    parser.add_argument("--first-tutor-name", help="首个招生目录的导师姓名")
    parser.add_argument("--apply", action="store_true", help="确认目标是新的隔离课堂库，允许写入并冻结")
    args = parser.parse_args()
    url = urlsplit(args.url)
    if url.scheme != "http" or url.netloc != f"127.0.0.1:{url.port}" or url.port is None or url.path not in ("", "/") or url.query or url.fragment:
        parser.error("必须指定 127.0.0.1 的课堂后端端口")
    try:
        records = read_rows(args.workbook)
        if not args.apply:
            print(f"名单校验通过：{len(records)} 行；未写入。")
            return
        client = Client(args.url.rstrip("/"))
        client.login("admin")
        tutor_name = args.first_tutor_name
        if tutor_name is not None and (not tutor_name.strip() or tutor_name != tutor_name.strip() or len(tutor_name) > 32):
            raise ValueError("导师姓名须为 1 至 32 个有效字符")
        batch = populate(client, records, tutor_name)
        assert projection(client.get(f"/handoff-batches/{batch}")) == [r[:4] for r in records]
        _, rows = workbook_value(client.post(f"/handoff-batches/{batch}/file"))
        assert [tuple(row) for row in rows] == [HEADERS, *(r[:4] for r in records)]
        print(f"已保存并验证移交批次 {batch}，{len(records)} 行与附件逐列、逐行一致。")
    except ValueError as error:
        parser.error(str(error))
    except Exception as error:
        # Do not dump service payloads or local rows into the console: they may contain login codes.
        parser.error(f"同步中止（{type(error).__name__}）。请在隔离环境检查后端；不要在部分导入的库中重跑。")


if __name__ == "__main__":
    main()
