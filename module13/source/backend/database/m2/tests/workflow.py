"""Run against an isolated local classroom instance; creates synthetic workflow records."""
import http.cookiejar
import io
import zipfile
import json
import os
from urllib.error import HTTPError
from urllib.request import build_opener, HTTPCookieProcessor, Request
from uuid import uuid4

BASE = "http://127.0.0.1:" + str(int(os.environ.get("PORT", "18080"))) + "/api"


class Client:
    def __init__(self, username):
        self.http = build_opener(HTTPCookieProcessor(http.cookiejar.CookieJar()))
        self.call("/auth/login", {"username": username, "password": os.environ["M2_TEST_PASSWORD"]})

    def call(self, path, data=None, expected=200):
        headers = {}
        payload = None
        if data is not None:
            csrf = self.call("/auth/csrf")
            headers[csrf["headerName"]] = csrf["token"]
            data = dict(data)
            resume = data.pop("resume", None)
            name = resume or data.pop("attachment", None) or data.pop("minutes", None)
            supplement = data.pop("supplement", None)
            payload = json.dumps(data).encode()
            if name:
                content = f"%PDF-1.4\n{name}\n%%EOF".encode()
                filename = name+".pdf"
                if name.endswith(".docx"):
                    filename = name
                    package = io.BytesIO()
                    with zipfile.ZipFile(package,"w",zipfile.ZIP_DEFLATED) as doc:
                        doc.writestr("[Content_Types].xml", "<Types/>")
                        doc.writestr("word/document.xml", "<document/>")
                    content = package.getvalue()
                if name=="invalid-format": content=b"plain text"
                boundary = uuid4().hex
                headers["Content-Type"] = "multipart/form-data; boundary=" + boundary
                payload = (f'--{boundary}\r\nContent-Disposition: form-data; name="data"\r\nContent-Type: application/json\r\n\r\n'.encode()
                           + payload + f'\r\n--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="{filename}"\r\nContent-Type: application/octet-stream\r\n\r\n'.encode()
                           + content)
                if isinstance(supplement,list):
                    for extra_name, extra_bytes in supplement:
                        payload += f'\r\n--{boundary}\r\nContent-Disposition: form-data; name="supplement"; filename="{extra_name}"\r\nContent-Type: application/octet-stream\r\n\r\n'.encode() + extra_bytes
                elif supplement:
                    payload += (f'\r\n--{boundary}\r\nContent-Disposition: form-data; name="supplement"; filename="feedback.pdf"\r\nContent-Type: application/pdf\r\n\r\n%PDF-1.4\n{supplement}\n%%EOF'.encode())
                if resume:
                    payload = (f'--{boundary}\r\nContent-Disposition: form-data; name="teacherId"\r\n\r\n{data["teacherId"]}\r\n--{boundary}\r\nContent-Disposition: form-data; name="resume"; filename="{filename}"\r\nContent-Type: application/pdf\r\n\r\n'.encode() + content)
                payload += f'\r\n--{boundary}--\r\n'.encode()
            else:
                headers["Content-Type"] = "application/json"
        req = Request(BASE + path, headers=headers, data=payload)
        try:
            response = self.http.open(req, timeout=10)
        except HTTPError as e:
            response = e
        with response:
            body = json.load(response)
            assert response.status == expected, (path, response.status, body)
            return body.get("data")


def verify_supervisor_selection():
    student, teacher, other = map(Client, ["student-c", "teacher-b", "teacher-a"])
    cases = "/m2/cases"
    supervisors = "/m1/supervisors"
    form = dict(level="硕士", title="导师关系联调", type="academic", source="project",
                keywords="导师；申请", attachment="supervisor-draft")
    assert student.call(cases + "/advisor")["teacherId"] is None
    student.call(cases, form, expected=400)
    application = student.call(supervisors + "/applications",
                               {"teacherId": "E202600003", "resume": "supervisor-resume"})
    assert student.call(cases + "/advisor")["teacherId"] is None
    teacher.call(supervisors + "/applications/" + application["applicationId"] + "/review",
                 {"approved": True, "opinion": "同意担任导师"})
    selected = student.call(cases + "/advisor")
    assert selected["teacherId"] == student.call(supervisors + "/mine")["teacherId"] == "E202600003"
    assert selected["name"]
    student.call(cases, {**form, "expectedAdvisor": "E202600001"}, expected=409)
    assert not student.call(cases)
    key = student.call(cases, {**form, "expectedAdvisor": selected["teacherId"]})
    path = cases + "/" + key
    assert student.call(path)["advisor"] == selected
    task=next(row for row in teacher.call(cases) if row["id"] == key)
    assert task["myTask"] == "导师审核" and task["studentName"] == "张宇同学"
    assert teacher.call(path)["thesis"]["studentName"] == task["studentName"]
    assert all(row["id"] != key for row in other.call(cases))
    other.call(path, expected=403)
    teacher.call(path + "/MASTER_OK", {"verifiedLevel": "硕士", "note": "同意送审"})
    assert all(row["id"] != key for row in teacher.call(cases))
    assert any(row["title"] == form["title"] and row["label"] == "同意送审" and row["studentName"] == task["studentName"] for row in teacher.call(cases+"/handled"))
    assert all(row["title"] != form["title"] for row in other.call(cases+"/handled"))
    student.call(cases+"/handled",expected=403)
    print("PASS: confirmed M1 selection routes the M2 submission and teacher worklist")


def main():
    student, advisor, expert, admin, other = map(Client, ["student-a","teacher-a","teacher-b","admin","student-b"])
    student.call("/m2/cases", {"level":"硕士","title":"文件格式校验","attachment":"invalid-format"},expected=400)
    info=dict(title="论文快照",titleEn="Thesis title",type="academic",source="project",keywords="研究；应用")
    extras=[("measurements.csv",b"time,value\n1,100"),("readme.txt",b"Supporting notes")]
    student.call("/m2/cases",{**info,"level":"硕士","attachment":"draft","supplement":[extras[0],("broken.xlsx",b"not a workbook")]},expected=400)
    key = student.call("/m2/cases", {**info,"supplement":extras,"level":"硕士","title":"联调论文 " + uuid4().hex[:8],"attachment":"demo-draft"})
    path = "/m2/cases/" + key
    student.call("/m2/cases", {"level":"硕士","title":"重复申请","attachment":"demo-repeat"}, expected=409)
    assert [r["id"] for r in student.call("/m2/cases")] == [key]
    detail=student.call(path)
    ids=detail["forms"][0]["supplement_ids"]
    assert len(ids)==len(extras)
    for file_id, (filename,original) in zip(ids,extras):
        assert any(f["file_id"]==file_id and f["file_name"]==filename for f in detail["files"])
        with advisor.http.open(BASE+path+"/files/"+file_id) as response:
            assert response.read()==original
    first = next(f for f in detail["files"] if f["purpose"]=="论文草稿")
    assert first["file_name"] == "demo-draft.pdf"
    download = path + "/files/" + first["file_id"]
    with advisor.http.open(BASE + download) as response:
        assert response.read() == b"%PDF-1.4\ndemo-draft\n%%EOF"
    other.call(download,expected=403)
    other.call(path, expected=403)
    expert.call(path, expected=403)

    def act(user, step, status=200, **fields):
        return user.call(path + "/" + step, {**(info if step in ("SUBMIT","RESUBMIT","APPLY") else {}),"note":"课堂联调意见", **fields}, status)

    review = dict(attachment="review", reviewItemCount="1", itemCode0="方法", itemScore0="85", itemOpinion0="请补充方法依据")
    act(student, "MASTER_OK", 403)
    act(advisor, "MASTER_BACK")
    act(student, "RESUBMIT", attachment="demo-draft-2")
    act(advisor, "MASTER_OK",400, verifiedLevel="博士")
    act(advisor, "MASTER_OK", verifiedLevel="硕士")
    act(student, "SUBMIT", attachment="demo-version-1", type="academic", source="project")
    act(admin, "INTAKE", 409, batch="TEST", expert="teacher-b", expertEvidence="教学测试审核单",expertGroup="A组")
    act(advisor, "RECOMMEND", batch="TEST")
    assert admin.call(path)["forms"][0]["recommendation"] == "课堂联调意见"
    act(admin, "INTAKE", 400, batch="TEST", expert="unknown")
    act(admin, "INTAKE", batch="TEST", expert="teacher-b", expertEvidence="教学测试审核单",expertGroup="A组")
    assert expert.call(path)["actions"][0]["code"] == "REVIEW"
    assert expert.call(path)["thesis"].get("studentName") is None
    assert next(row for row in expert.call("/m2/cases") if row["id"]==key).get("studentName") is None
    act(advisor, "REVIEW", 403, score="80", result="通过")
    act(expert, "REVIEW", **review, score="80", result="修改")
    act(admin, "MODIFY")
    source = student.call(path)["reviews"][0]["items"][0]["item_id"]
    act(student, "REVISION", 400, attachment="demo-version-1", sourceId=source, location="第3页", locator="意见1")
    act(student, "REVISION", attachment="demo-version-2", supplement="feedback", sourceId=source, location="第3页", locator="评阅意见1",
        itemCount="2", sourceId1=source, location1="第4页", locator1="评阅意见2", response1="已补充结果说明")
    assert len(advisor.call(path)["responses"]) == 2
    assert advisor.call(path)["responses"][0]["feedback_file_id"]
    act(advisor, "VERIFY")
    act(admin, "REREVIEW", expert="teacher-b", expertEvidence="教学测试审核单",expertGroup="复评组")
    act(expert, "REVIEW", **review, score="86", result="通过")
    act(admin, "SUMMARY")
    assert student.call(path)["thesis"]["stage"] == "待上会"
    act(student, "APPLY", 409, attachment="defense")
    act(admin, "NOMINATE", 400, attachment="candidate",batch="TEST",category="管理学")
    act(admin, "NOMINATE", attachment="candidate",batch="TEST",category="管理学",
        training="已通过", credits="已通过", trainingEvidence="培养计划完成记录001", creditEvidence="学分核验001")
    vote = dict(session="演示会议", batch="TEST", date="2026-11-30T11:00", expected="4", category="管理学", present="3", yes="3", no="0", abstain="0", result="同意授予")
    act(admin, "VOTE", 400, **(vote | {"yes":"2"}))
    act(admin, "VOTE", 400, **(vote | {"expected":"2"}))
    act(admin, "VOTE", 400, **(vote | {"batch":"未列入批次"}))
    vote_version = admin.call(path)["version"]
    act(admin, "VOTE", **(vote | {"result":"暂缓","session":"前次会议", "version":vote_version}))
    act(admin, "VOTE", 409, **(vote | {"version":vote_version}))
    act(admin, "VOTE", **vote)
    assert sorted(v["decision"] for v in admin.call(path)["votes"]) == ["同意授予","暂缓"]
    act(admin, "GRANT", attachment="demo-decision",awardDate="2026-11-30", date="2026-11-30T12:00")
    draft_version = student.call(path)["version"]
    act(student, "SAVE_REPORT", payload="演示草稿", version=draft_version)
    act(student, "SAVE_REPORT", 409, payload="过期页面", version=draft_version)
    assert student.call(path)["material"]["报盘填报内容"] == "演示草稿"
    act(student, "REPORT",400,payload="资料未核对",reportCategory="错误类别")
    act(student, "REPORT", reportStudent=student.call(path)["thesis"]["student"],reportCategory="管理学",reportDate="2026-11-30",payload="第一轮")
    first_submission_version = admin.call(path)["version"]
    act(admin, "RETURN_REPORT", version=first_submission_version)
    act(student, "REPORT",400,payload="资料未核对",reportCategory="错误类别")
    act(student, "REPORT", reportStudent=student.call(path)["thesis"]["student"],reportCategory="管理学",reportDate="2026-11-30",payload="第二轮")
    assert admin.call(path)["material"]["报盘填报内容"] == "第二轮"
    act(admin, "CONFIRM", 409, version=first_submission_version)
    act(admin, "CONFIRM", version=admin.call(path)["version"])
    rounds = student.call(path)["submissions"]
    assert [(r["round_no"],r["content"],r["action_code"]) for r in rounds] == [(2,"第二轮","CONFIRM"),(1,"第一轮","RETURN_REPORT")]
    act(admin, "CONFIRM", 409)
    completed = student.call(path)
    assert completed["thesis"]["stage"] == "已确认"
    assert len(completed["files"]) == 11
    assert "答辩成绩" not in completed["material"] and completed["material"]["学位类别"]=="管理学"
    student = other
    key = student.call("/m2/cases", {**info,"level":"博士","title":"博士联调 " + uuid4().hex[:8],"attachment":"demo-phd.docx"})
    path = "/m2/cases/" + key
    act(student, "SUBMIT", 409)
    act(admin, "PHD_PLAN",verifiedLevel="博士",date="2026-11-28T09:00",venue="预答辩室",panel="teacher-a")
    act(admin, "PHD_BACK", attachment="predefense-back")
    act(student, "RESUBMIT", attachment="demo-phd-2")
    act(admin, "PHD_PLAN",verifiedLevel="博士",date="2026-11-29T09:00",venue="预答辩室",panel="teacher-b")
    act(admin, "PHD_OK", attachment="predefense-ok")
    act(student, "SUBMIT", attachment="demo-phd-v1", type="academic", source="project")
    act(admin, "UNIT_RECOMMEND", batch="TEST")
    act(admin, "INTAKE", batch="TEST", expert="teacher-a,teacher-b", expertEvidence="教学测试审核单",expertGroup="A组,B组")
    act(expert, "REVIEW", 400, **review, score="100.01", result="通过")
    act(expert, "REVIEW", **review, score="90.25", result="通过")
    pending = advisor.call(path)
    assert not any(pending[k] for k in ["reviews","sources","history","material"])
    act(admin, "SUMMARY", 409)
    act(advisor, "REVIEW", **review, score="82", result="复评")
    assert len(admin.call(path)["reviews"]) == 2
    act(admin, "REASSIGN", expert="teacher-b", expertEvidence="教学测试审核单",expertGroup="A组")
    act(expert, "REVIEW", **review, score="88", result="通过")
    act(admin, "SUMMARY")
    act(student, "APPLY", attachment="doctoral-defense")
    act(expert, "ADVISE")
    act(admin, "ARRANGE",400, training="未通过",credits="已通过")
    act(admin, "ARRANGE", training="已通过",credits="已通过",trainingEvidence="培养成绩单001",creditEvidence="学分核验001",duties="主席,委员",committee="teacher-a,teacher-b", venue="答辩室", date="2026-11-30T10:00")
    act(admin, "DEFENSE", minutes="doctoral-minutes", score="90")
    act(admin, "NOMINATE", attachment="doctoral-candidate",batch="TEST",category="管理学")
    act(admin, "VOTE", **vote)
    act(admin, "GRANT", attachment="doctoral-grant",awardDate="2026-11-30", date="2026-11-30T12:00")
    act(student, "REPORT",400,payload="资料未核对",reportCategory="错误类别")
    act(student, "REPORT", reportStudent=student.call(path)["thesis"]["student"],reportCategory="管理学",reportDate="2026-11-30",payload="博士申报")
    act(admin, "CONFIRM")
    final = student.call(path)
    assert final["thesis"]["stage"] == "已确认"
    assert final["material"]["学位类别"] == "管理学" and final["material"]["答辩委员"]
    assert final["material"]["答辩成绩"] == 90 and final["votes"][0]["expected_count"] == 4
    print("PASS: doctoral pre-defense, multiple reviewers and reassignment")
    print("PASS: master's workflow, revision, voting, reporting, rejection and authorization")


if __name__ == "__main__":
    verify_supervisor_selection()
    main()
