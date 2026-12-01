"""Run once against the disposable M4 classroom schemas seeded by SQL 001–004."""
import argparse
import base64
import http.cookiejar
import io
import json
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from threading import Barrier
from urllib.error import HTTPError
from urllib.parse import urlencode, urlsplit
from urllib.request import HTTPCookieProcessor, Request, build_opener
from xml.etree import ElementTree
from zipfile import ZipFile


class Client:
    def __init__(self, base):
        self.base = base
        self.opener = build_opener(HTTPCookieProcessor(http.cookiejar.CookieJar()))
        self.checks = 0

    def call(self, path, body=None, *, method=None, expect=200, scope=None):
        method = method or ("GET" if body is None else "POST")
        headers = {"Accept": "application/json"}
        if method != "GET":
            token = self.call("/api/auth/csrf")
            headers[token["headerName"]] = token["token"]
        if body is not None:
            headers["Content-Type"] = "application/json"
        if path.startswith("/api/m4/"):
            params = {"unitId": "SEM", "batchId": "2024"}
            params.update(scope or {})
            path += ("&" if "?" in path else "?") + urlencode(params)
        data = json.dumps(body, ensure_ascii=False).encode() if body is not None else None
        request = Request(self.base + path, data=data, headers=headers, method=method)
        try:
            with self.opener.open(request, timeout=15) as response:
                status, payload = response.status, json.load(response)
        except HTTPError as error:
            status, payload = error.code, json.load(error)
        if status != expect or (expect == 200 and payload.get("code") != "OK"):
            raise AssertionError(f"{method} {path}: expected {expect}, received {status} {payload}")
        self.checks += 1
        return payload.get("data")

    def login(self, username):
        return self.call("/api/auth/login", {"username": username, "password": "admin123"})

    def get(self, path, **options):
        return self.call("/api/m4" + path, **options)

    def post(self, path, body=None, **options):
        return self.call("/api/m4" + path, body, method="POST", **options)


def nomination(client, level, candidate, catalog, category, group, seats, score):
    run = client.post("/nomination-runs", {"catalogEntryId": catalog, "category": category, "planGroup": group})
    assert run == {"candidates": 1, "nominated": 1, "availableSeats": seats}, run
    row = next(r for r in client.get("/nominations/" + level)
               if r["candidate_id"] == candidate and r["current_nomination"])
    assert row["decision"] == "NOMINATED" and row["evaluation_score"] == score, row
    return row["nomination_id"]


def official(client, level, nomination_id, key, name, notice, *, version=1, expect=200, status="CONFIRMED"):
    return client.post("/admissions/import", {
        "level": level, "nominationId": nomination_id, "sourceAdmissionNo": key, "listBatchNo": "MOCK-OFFICIAL",
        "version": version, "status": status, "candidateName": name, "noticeNo": notice,
        "sourceRef": "课程模拟招生办名单 " + str(version), "sourceConfirmedAt": "2024-04-05T09:00:00",
    }, expect=expect)


def nominate_review(client, level, nomination_id, decision, *, expect=200):
    return client.post(f"/nominations/{level}/{nomination_id}/actions",
                       {"decision": decision, "sourceRef": "课程业务依据 " + decision}, expect=expect)


def approve_nomination(client, level, nomination_id):
    nominate_review(client, level, nomination_id, "APPROVE", expect=409)
    precheck = nominate_review(client, level, nomination_id, "PRECHECK")
    assert precheck["prechecked"] and precheck["review_result"] == "PENDING"
    nominate_review(client, level, nomination_id, "PUBLISH", expect=409)
    for decision in ("APPROVE", "PUBLISH", "UPSTREAM_REVIEW"):
        nominate_review(client, level, nomination_id, decision)
    history = client.get(f"/nominations/{level}/{nomination_id}/actions")
    assert [item["action_code"] for item in history] == ["PRECHECK", "APPROVE", "PUBLISH", "UPSTREAM_REVIEW"]
    assert all(row["source_ref"] and row["actor_id"] and row["acted_at"] for row in history)


def arrive(client, row, *, expect=200):
    return client.post(f"/admissions/{row['record_id']}/arrival", {
        "admissionId": row["admission_id"], "expectedVerificationVersion": row["verification_version"],
    }, expect=expect)


def prelim(client, row, *, result="PASSED", matches=True, expect=200):
    return client.post(f"/admissions/{row['record_id']}/preliminary", {
        "admissionId": row["admission_id"], "expectedVerificationVersion": row["verification_version"],
        "identityMatches": matches, "noticeMatches": matches, "result": result,
        "evidence": "课程证件和通知书核验", "reason": "" if result == "PASSED" else "模拟证件不相符",
    }, expect=expect)


def workbook_value(payload):
    data = base64.b64decode(payload["base64"])
    with ZipFile(io.BytesIO(data)) as workbook:
        assert workbook.testzip() is None
        root = ElementTree.fromstring(workbook.read("xl/worksheets/sheet1.xml"))
    ns = {"s": "http://schemas.openxmlformats.org/spreadsheetml/2006/main"}
    rows = []
    for row in root.findall(".//s:row", ns):
        cells = row.findall("s:c", ns)
        assert all(cell.get("t") == "inlineStr" for cell in cells)
        rows.append([cell.find("s:is/s:t", ns).text for cell in cells])
    return data, rows


def catalog_workflow(client):
    qualifier = dict(sourceNo="QA-QUAL-M4", sourceVersion=1, tutorId="QA-TUTOR-M4", academicTitle="教授",
                     admissionYear=2024, majorCode="QA-MAJOR-M4", education="MASTER", degree="ACADEMIC",
                     studyMode="FULL_TIME", status="VALID", postGrade=2)
    q = client.post("/qualifications/import", qualifier)
    assert q == client.post("/qualifications/import", qualifier)
    c = dict(entryCode="QA-CATALOG-M4", admissionYear=2024, majorCode="QA-MAJOR-M4", majorName="测试目录",
             education="MASTER", degree="ACADEMIC", studyMode="FULL_TIME", plannedQuota=0)
    first = client.post("/catalogs", c)

    def action(cid, name, **kwargs):
        client.post(f"/catalogs/{cid}/actions", {"action": name, "sourceRef": "课程目录依据 " + name}, **kwargs)

    action(first, "APPROVE", expect=409)
    action(first, "SUBMIT")
    action(first, "RETURN")
    latest = client.post("/catalogs", {**c, "previousId": first})
    for decision in ("SUBMIT", "PRECHECK", "APPROVE"):
        action(latest, decision)
    client.post(f"/catalogs/{latest}/publish", {"qualificationIds": [74002001]}, expect=409)
    client.post(f"/catalogs/{latest}/publish", {"qualificationIds": [q]})
    assert len(client.get(f"/catalogs/{first}/actions")) == 2
    client.post("/qualifications/import", {**qualifier, "sourceVersion": 2, "status": "REVOKED"})
    client.post(f"/catalogs/{latest}/publish", {"qualificationIds": [q]}, expect=409)
    client.post(f"/catalogs/{latest}/withdraw")


def master_records(client):
    c = 74003001
    a, b = 74005001, 74005002
    client.post(f"/master/applications/{a}/scores", {"expectedVersion": 0, "initialScore": 332,
                "initialScoreRef": "模拟初试", "retestScore": 82, "result": "QUALIFIED"}, expect=409)
    for app, status in ((a, "PASSED"), (b, "FAILED")):
        client.post(f"/master/applications/{app}/eligibility", {"status": status, "note": "课程资格核验依据"})
    score = {"expectedVersion": 0, "initialScore": 332, "initialScoreRef": "模拟初试", "retestScore": 82, "result": "QUALIFIED"}
    first = client.post(f"/master/applications/{a}/scores", score)
    assert first["scores"][0]["version"] == 1
    assert client.post(f"/master/applications/{a}/scores", score)["scores"] == first["scores"]
    client.post(f"/master/applications/{a}/scores", {**score, "retestScore": 83}, expect=409)
    revised = client.post(f"/master/applications/{a}/scores", {**score, "expectedVersion": 1, "retestScore": 84})
    assert [row["version"] for row in revised["scores"]] == [2, 1]
    m = nomination(client, "MASTER", "M4-MOCK-CANDIDATE-01", c, "MASTER_FIRST", "MASTER", 3, 75.2)
    official(client, "MASTER", m, "QA-FIRST", "模拟新生甲", "00017", expect=409)
    nominate_review(client, "MASTER", m, "RETURN")
    nominate_review(client, "MASTER", m, "PUBLISH", expect=409)
    m = nomination(client, "MASTER", "M4-MOCK-CANDIDATE-01", c, "MASTER_FIRST", "MASTER", 3, 75.2)
    approve_nomination(client, "MASTER", m)
    main = official(client, "MASTER", m, "QA-FIRST", "模拟新生甲", "00017")
    assert official(client, "MASTER", m, "QA-FIRST", "模拟新生甲", "00017")["admission_id"] == main["admission_id"]

    for category, key, eligible_seats, init, retest, result in (
            ("MASTER_EXEMPT", "EXEMPT", 2, None, 88, 88),
            ("MASTER_TRANSFER", "TRANSFER", 1, 340, 84, 78)):
        info = dict(catalogEntryId=c, category=category, sourceApplicationNo="QA-APP-" + key,
                    candidateId="QA-CAND-" + key, materialVersion=1, materialRef="课程复试名单、资格证明 " + key)
        application = client.post("/master/applications/import", info)
        client.post(f"/master/applications/{application}/eligibility", {"status": "PASSED", "note": "未确认"}, expect=409)
        assert client.post("/master/applications/import", {**info, "retestConfirmedAt": "2024-03-15T09:00:00"}) == application
        client.post(f"/master/applications/{application}/eligibility", {"status": "PASSED", "note": "复试确认与资格依据"})
        client.post(f"/master/applications/{application}/scores", {"expectedVersion": 0, "initialScore": init,
                    "initialScoreRef": "模拟初试" if init else None, "retestScore": retest, "result": "QUALIFIED",
                    "bonuses": [{"code": "QA_BONUS", "score": 2, "sourceRef": "课程模拟政策加分材料"}] if init else []})
        if category == "MASTER_TRANSFER":
            client.post("/nomination-runs", {"catalogEntryId": c, "category": category, "planGroup": "MASTER"}, expect=409)
            policy = client.post("/admission-rules", {
                "catalogEntryId": c, "category": category, "sourceRef": "课程模拟调剂政策",
                "parameters": {"initialWeight": 0.5, "maxInitial": 500, "maxAssessment": 100,
                               "minimumAssessment": 60, "tieBreak": "RETEST", "maxBonus": 3,
                               "allowedBonusCodes": ["QA_BONUS"]},
            })
            client.post(f"/admission-rules/{policy}/approve")
        nid = nomination(client, "MASTER", info["candidateId"], c, category, "MASTER", eligible_seats, result)
        nominate_review(client, "MASTER", nid, "PRECHECK", expect=409)
        notice = {"noticeNo": "QA-NOTICE-" + key, "sentAt": "2024-03-18T09:00:00",
                  "deadline": "2024-03-19T09:00:00", "response": "ACCEPTED",
                  "respondedAt": "2024-03-18T12:00:00", "sourceRef": "模拟服务系统响应"}
        client.post(f"/nominations/MASTER/{nid}/confirmations",
                    {**notice, "respondedAt": "2024-03-20T09:00:00"}, expect=400)
        client.post(f"/nominations/MASTER/{nid}/confirmations", notice)
        approve_nomination(client, "MASTER", nid)
        official(client, "MASTER", nid, "QA-" + key, "模拟新生" + key, "M000-" + key)
    return main, m


def doctor_record(client):
    c = 74003002
    info = {"catalogEntryId": c, "sourceApplicationNo": "QA-DOCTOR", "candidateId": "QA-CAND-DOCTOR",
            "tutorId": "M4-MOCK-TUTOR-02", "planGroup": "DOCTOR-MOCK-A", "materialVersion": 1,
            "materials": [{"code": "QUAL", "type": "学术材料", "ref": "课程博士材料第一批"}]}
    application = client.post("/doctoral/applications/import", info)
    base = f"/doctoral/applications/{application}"
    failed = client.post(base + "/material-review", {"materialVersion": 1, "result": "FAILED", "evidence": "第一批缺资格材料"})
    assert client.post("/doctoral/applications/import", {**info, "materialVersion": 2}) == application
    active = client.post(base + "/material-review", {"materialVersion": 2, "result": "PASSED", "score": 70, "evidence": "补正后材料齐备"})
    condition = next(r for r in client.get(f"/doctoral/conditions?catalogEntryId={c}") if r["condition_status"] == "CONFIRMED")
    client.post(base + "/shortlist", {"reviewId": failed, "ruleId": condition["screening_rule_id"],
                "shortlisted": True, "conditionsMet": True, "evidence": "旧批次"}, expect=409)
    client.post(base + "/shortlist", {"reviewId": active, "ruleId": condition["screening_rule_id"],
                "shortlisted": True, "conditionsMet": True, "evidence": "符合普通招考入围条件"})
    exam = {"reviewId": active, "expectedVersion": 0, "result": "QUALIFIED", "schemeRef": "课程博士考核方案",
            "components": [{"code": "PANEL", "score": 89, "maxScore": 100}]}
    client.post(base + "/assessments", exam)
    client.post(base + "/assessments", {**exam, "components": [{"code": "PANEL", "score": 90, "maxScore": 100}]}, expect=409)
    nid = nomination(client, "DOCTOR", "QA-CAND-DOCTOR", c, "DOCTORAL_GENERAL", "DOCTOR-MOCK-A", 1, 89)
    approve_nomination(client, "DOCTOR", nid)
    return official(client, "DOCTOR", nid, "QA-DOCTOR", "模拟博士新生", "B202410008120100001")


def handoff_flow(client, main, master_nomination, doctor, output):
    prelim(client, main, expect=409)
    main = arrive(client, main)
    doctor = arrive(client, doctor)
    doctor = prelim(client, doctor, result="FAILED", matches=False)
    prelim(client, main, matches=False, expect=400)
    main = prelim(client, main)

    client.post("/handoff-batches", expect=409)
    code_path = f"/api/m4/admissions/{main['record_id']}/online-checkin-code"
    client.call(code_path, {"code": "a01234"}, method="PUT", expect=400)
    client.call(code_path, {"code": "A01234"}, method="PUT")
    client.call(f"/api/m4/admissions/{doctor['record_id']}/online-checkin-code",
                {"code": "A01234"}, method="PUT", expect=409)
    preview = client.post("/handoff-batches")
    assert main["admission_major"] and doctor["admission_major"] and main["admission_major"] != doctor["admission_major"]
    assert preview["members"] == [{"candidate_name": "模拟新生甲", "admission_major": main["admission_major"],
                                    "notice_no": "00017", "online_code": "A01234"}]
    assert any(row["recordId"] == doctor["record_id"] for row in preview["exclusions"])
    bid = preview["batch"]["handoff_id"]
    assert client.get(f"/handoff-batches/{bid}") == preview["members"]
    client.post(f"/handoff-batches/{bid}/file", expect=409)
    client.post(f"/handoff-batches/{bid}/freeze")
    file = client.post(f"/handoff-batches/{bid}/file")
    assert file["fileName"] == f"新生移交名单-{bid}.xlsx"
    data, rows = workbook_value(file)
    assert rows == [["录取证书编号", "姓名", "录取专业", "网上报道登录码"],
                    ["00017", "模拟新生甲", main["admission_major"], "A01234"]], rows
    if output:
        (output / "新生移交名单.xlsx").write_bytes(data)

    corrected = official(client, "MASTER", master_nomination, "QA-FIRST", "模拟新生甲", "00018", version=2)
    assert corrected["record_id"] == main["record_id"] and corrected["verification_version"] == 0
    arrive(client, main, expect=409)
    client.post(f"/handoff-batches/{bid}/file", expect=409)
    assert next(r for r in client.get("/handoff-batches") if r["handoff_id"] == bid)["handoff_status"] == "NEEDS_CORRECTION"
    assert [event["action_code"] for event in client.get(f"/handoff-batches/{bid}/history")] == [
        "SOURCE_CHANGED", "DOWNLOAD", "FREEZE", "PREVIEW"]
    admit = prelim(client, arrive(client, corrected))
    assert admit["preliminary_result"] == "PASSED"
    history = client.get(f"/admissions/{main['record_id']}/history")
    assert len(history["admissions"]) == 2 and len(history["verifications"]) == 4
    withdrawn = official(client, "MASTER", master_nomination, "QA-FIRST", "模拟新生甲", "00018",
                         version=3, status="REVOKED")
    assert withdrawn["confirmation_status"] == "REVOKED"
    assert client.post("/handoff-batches")["batch"] is None
    doctor = prelim(client, doctor)
    assert doctor["preliminary_result"] == "PASSED"
    client.call(f"/api/m4/admissions/{doctor['record_id']}/online-checkin-code", {"code": "B00029"}, method="PUT")
    doctoral_preview = client.post("/handoff-batches")
    assert doctoral_preview["members"] == [{"notice_no": doctor["admission_notice_no"],
        "candidate_name": doctor["candidate_name"], "admission_major": doctor["admission_major"], "online_code": "B00029"}]


def check_limited_access(base, username):
    reviewer = Client(base)
    reviewer.login(username)
    assert set(reviewer.get("/operation-grants")) == {"MASTER_VIEW", "MASTER_REVIEW", "CATALOG_VIEW", "HANDOFF_VIEW"}
    reviewer.get("/operation-grants", expect=403, scope={"batchId": "2025"})
    applications = reviewer.get("/master/applications")
    assert any(item["applicationId"] == 74005001 for item in applications)
    app = "/master/applications/74005001"
    result = reviewer.post(app + "/eligibility", {"status": "PASSED", "note": "课程资格核验依据"})
    assert result["application"]["reviewStatus"] == "PASSED"
    reviewer.post(app + "/scores", {"expectedVersion": 0, "initialScore": 332,
                  "initialScoreRef": "模拟初试", "retestScore": 82, "result": "QUALIFIED"}, expect=403)
    reviewer.get("/doctoral/applications", expect=403)
    reviewer.get("/admissions", expect=403)
    assert any(item["catalog_entry_id"] == 74003001 for item in reviewer.get("/catalogs"))
    reviewer.post("/catalogs/74003001/actions",
                  {"action": "APPROVE", "sourceRef": "测试禁止越权审定"}, expect=403)
    nomination = reviewer.get("/nominations/MASTER")[0]
    nominate_review(reviewer, "MASTER", nomination["nomination_id"], "PRECHECK", expect=403)
    nominate_review(reviewer, "MASTER", nomination["nomination_id"], "APPROVE", expect=403)
    batch = reviewer.get("/handoff-batches")[0]
    reviewer.post(f"/handoff-batches/{batch['handoff_id']}/file", expect=403)
    print("PASS: same-scope reviewer can read and review assigned material; scoring, other areas, approval and download denied")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("url", help="Local isolated backend URL, for example http://127.0.0.1:28080")
    parser.add_argument("--output", type=Path)
    parser.add_argument("--after-restart", action="store_true")
    parser.add_argument("--limited-username", help="Optional classroom reviewer to exercise stage-specific rights after restart")
    args = parser.parse_args()
    if args.limited_username and not args.after_restart:
        parser.error("--limited-username requires --after-restart")
    url = urlsplit(args.url)
    if url.scheme != "http" or url.hostname not in ("127.0.0.1", "localhost") or url.path not in ("", "/") or url.query:
        parser.error("only a local disposable HTTP backend is supported")
    client = Client(args.url.rstrip("/"))
    client.call("/api/m4/admissions", expect=401)
    for username in ("student-a", "teacher-a"):
        actor = Client(client.base)
        actor.login(username)
        actor.get("/admissions", expect=403)
    user = client.login("admin")
    assert any(item["name"] == "admission" and len(item["services"]) == 6 for item in user["menus"])
    client.get("/admissions", expect=403, scope={"batchId": "2025"})
    if args.after_restart:
        paths = ("/master/applications", "/nominations/MASTER", "/published-catalog?level=MASTER")
        start_together = Barrier(len(paths), timeout=10)

        def load_master_page(path):
            start_together.wait()
            return client.get(path)

        with ThreadPoolExecutor(max_workers=len(paths)) as browser:
            assert all(browser.map(load_master_page, paths))
        print("PASS: concurrent master-page reads with authenticated session")
        rows = client.get("/admissions")
        assert len(rows) == 4
        assert next(row for row in rows if row["source_admission_no"] == "QA-FIRST")["confirmation_status"] == "REVOKED"
        assert next(row for row in rows if row["source_admission_no"] == "QA-DOCTOR")["preliminary_result"] == "PASSED"
        assert any(row["handoff_status"] == "NEEDS_CORRECTION" for row in client.get("/handoff-batches"))
        print("PASS: persisted admission, verification and handoff states after restart")
        if args.limited_username:
            check_limited_access(client.base, args.limited_username)
        return

    if client.get("/admissions") or client.get("/nominations/MASTER"):
        parser.error("workflow smoke needs a fresh classroom database; existing admissions or nominations found")
    if args.output:
        args.output.mkdir(parents=True, exist_ok=True)
    catalog_workflow(client)
    master, master_nomination = master_records(client)
    doctor = doctor_record(client)
    handoff_flow(client, master, master_nomination, doctor, args.output)
    print(f"PASS: {client.checks} scoped HTTP checks, master's and doctoral routes, correction/revocation, and the handoff export")


if __name__ == "__main__":
    main()
