// 输入均来自服务端已经校验当前老师权限的查询结果。
export function teacherRequests(applications, appointments, students = []) {
  const names = new Map(students.map((s) => [s.studentId, s.studentName]));
  return [
    ...applications
      .filter(
        (a) => a.category === 'SCHOLARSHIP' && a.status === 'WAIT_TEACHER',
      )
      .map((a) => ({
        key: `application:${a.id}`,
        id: a.id,
        service: 'scholarship',
        title: '国家奖学金 · 待导师意见',
        studentId: a.studentId,
        studentName: names.get(a.studentId) || a.studentId,
        description: a.period,
      })),
    ...appointments
      .filter((a) => a.canApprove && a.record.status === 'APPLIED')
      .map((a) => ({
        key: `appointment:${a.record.id}`,
        id: a.record.id,
        service: 'assistantships',
        title: `${{ TEACHING: '助教', ADMIN: '助管', RESEARCH: '助研' }[a.job.kind]}岗位 · 待审批`,
        studentId: a.record.studentId,
        studentName: a.studentName,
        description: a.job.title,
      })),
  ];
}

export function notifyInboxChanged() {
  window.dispatchEvent(new Event('m3:inbox-changed'));
}
