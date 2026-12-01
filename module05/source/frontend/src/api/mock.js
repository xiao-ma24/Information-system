// 仅用于无后端时跑通流程：接口形如 {method,path} → handler
// 接数据库后把 VITE_USE_MOCK 置为 false，本文件不参与请求

const PERMS = {
  student: ['doc.read', 'doc.create', 'bill.pay'],
  teacher: ['doc.read', 'doc.create', 'payslip.read'],
  dept: ['doc.read', 'doc.create', 'payslip.read', 'approve.dept', 'payroll.confirm', 'ledger.apply'],
  finance: [
    'doc.read', 'review.finance', 'pay.manage', 'ledger.read', 'ledger.review', 'recon.write',
    'payslip.read', 'payroll.prepare', 'payroll.review', 'payroll.pay', 'payroll.archive', 'payroll.read.all'
  ],
  admin: ['admin.user', 'ledger.read', 'doc.read', 'payroll.rule', 'payroll.standard', 'payroll.read.all']
}

const ROLE_LABEL = {
  student: '学生',
  teacher: '教职工',
  dept: '部门负责人',
  finance: '财务审核岗',
  admin: '系统管理员'
}

const db = {
  users: [
    { username: 'stu001', password: '123456', name: '张同学', no: '2022100123', dept: '计算机学院', role: 'student' },
    { username: 't001', password: '123456', name: '李老师', no: 'E20220015', dept: '教务处', role: 'teacher' },
    { username: 'd001', password: '123456', name: '王主任', no: 'E20180007', dept: '教务处', role: 'dept' },
    { username: 'f001', password: '123456', name: '张会计', no: 'E20190031', dept: '财务处', role: 'finance' },
    { username: 'admin', password: '123456', name: '系统管理员', no: 'A0001', dept: '信息中心', role: 'admin' }
  ],
  bills: [
    { id: 'B001', username: 'stu001', item: '学费（2026—2027 学年）', period: '2026-2027', amount: 4800, status: '待缴', due: '2026-12-10' },
    { id: 'B002', username: 'stu001', item: '住宿费（2026—2027 学年）', period: '2026-2027', amount: 1200, status: '待缴', due: '2026-12-10' },
    { id: 'B003', username: 'stu001', item: '大学英语四级考试费', period: '202611', amount: 200, status: '待缴', due: '2026-11-30' },
    { id: 'B004', username: 'stu001', item: '教材代收费', period: '2026-2027', amount: 300, status: '已缴', due: '2026-09-30', payNo: 'SF20261100000001' }
  ],
  payments: [
    { id: 'P001', username: 'stu001', no: 'SF20261100000001', item: '教材代收费', amount: 300, channel: '微信支付', time: '2026-09-12 10:21', status: '已到账' }
  ],
  documents: [
    {
      id: 'R202600000000123', username: 't001', type: '01', applicant: '李老师', applicantNo: 'E20220015',
      dept: '教务处', summary: '实验室耗材采购', amount: 1200, account: 'YS20270010020001',
      inboundNo: 'RK202611230018', invoiceNo: '04512233', assetAmount: 1500,
      status: '待签批', createdAt: '2026-11-23 09:12',
      history: [{ node: '提交受理', by: '李老师', time: '2026-11-23 09:12', opinion: '' }]
    },
    {
      id: 'R202600000000109', username: 't001', type: '01', applicant: '李老师', applicantNo: 'E20220015',
      dept: '教务处', summary: '教学用打印纸', amount: 560, account: 'YS20270010020001',
      inboundNo: 'RK202610150004', invoiceNo: '04500981', assetAmount: 620,
      status: '已退回', createdAt: '2026-11-19 14:30',
      history: [
        { node: '提交受理', by: '李老师', time: '2026-11-19 14:30', opinion: '' },
        { node: '财务审核', by: '张会计', time: '2026-11-20 09:05', opinion: '附件缺签批扫描件' }
      ]
    },
    {
      id: 'A202600000000018', username: 'stu001', type: '02', applicant: '张同学', applicantNo: '2022100123',
      dept: '计算机学院', summary: '国家助学金（秋季）', amount: 3300, account: '',
      inboundNo: '', invoiceNo: '', assetAmount: null,
      status: '待审核', createdAt: '2026-11-22 16:40',
      history: [{ node: '提交受理', by: '张同学', time: '2026-11-22 16:40', opinion: '' }]
    }
  ],
  payslips: [
    {
      month: '202611', username: 't001', batch: 'FF20261101', gross: 5120, social: 512,
      tax: 30.6, other: 0, net: 4577.4, paidAt: '2026-11-15',
      items: [
        { code: '01', name: '基本工资', amount: 4800 },
        { code: '02', name: '课时费', amount: 320 },
        { code: '03', name: '社保公积金个人部分', amount: -512 },
        { code: '04', name: '代扣个人所得税', amount: -30.6 }
      ]
    },
    {
      month: '202610', username: 't001', batch: 'FF20261002', gross: 5120, social: 512,
      tax: 30.6, other: 0, net: 4577.4, paidAt: '2026-10-15',
      items: [
        { code: '01', name: '基本工资', amount: 4800 },
        { code: '02', name: '课时费', amount: 320 },
        { code: '03', name: '社保公积金个人部分', amount: -512 },
        { code: '04', name: '代扣个人所得税', amount: -30.6 }
      ]
    }
  ],
  accounts: [
    { code: 'YS20270010020001', unit: '教务处', project: '02', quota: 50000, used: 12400, balance: 37600, status: '正常', date: '2027-01-05' },
    { code: 'YS20270010030002', unit: '教务处', project: '03', quota: 20000, used: 20000, balance: 0, status: '冻结', date: '2027-01-05' },
    { code: 'YS20270034003001', unit: '科研处', project: '03', quota: 120000, used: 86500, balance: 33500, status: '正常', date: '2027-01-08' },
    { code: 'YS20270051002001', unit: '后勤处', project: '02', quota: 80000, used: 73200, balance: 6800, status: '正常', date: '2027-02-02' }
  ],
  budgetApplications: [
    {
      id: 'BA202600000001', applicant: '王主任', applicantNo: 'E20180007', dept: '教务处', unit: '教务处',
      year: 2027, project: '04', projectName: '实验设备购置', quota: 18000,
      reason: '新增本科实验设备，申报 2027 年预算', status: '待审核', accountCode: '',
      createdAt: '2026-11-24 10:20', reviewedBy: '', reviewedAt: '', reviewOpinion: '',
      history: [{ node: '提交申请', by: '王主任', time: '2026-11-24 10:20', opinion: '' }]
    },
    {
      id: 'BA202600000002', applicant: '王主任', applicantNo: 'E20180007', dept: '教务处', unit: '教务处',
      year: 2027, project: '05', projectName: '图书资料购置', quota: 60000,
      reason: '补充专业图书与数据库资源', status: '已退回', accountCode: '',
      createdAt: '2026-11-20 09:10', reviewedBy: '张会计', reviewedAt: '2026-11-21 15:30',
      reviewOpinion: '申请额度超出教务处年度预算控制数，请压减后重报',
      history: [
        { node: '提交申请', by: '王主任', time: '2026-11-20 09:10', opinion: '' },
        { node: '财务审核', by: '张会计', time: '2026-11-21 15:30', opinion: '申请额度超出教务处年度预算控制数，请压减后重报' }
      ]
    }
  ],
  recon: [
    { id: 'FL20261123001', payer: '张同学', amount: 4800, time: '2026-11-23 09:02', result: '已匹配', recordNo: 'SF20261100000018' },
    { id: 'FL20261123002', payer: '李同学', amount: 1200, time: '2026-11-23 09:15', result: '未匹配', recordNo: '' },
    { id: 'FL20261123003', payer: '王同学', amount: 6000, time: '2026-11-23 10:41', result: '多缴挂账', recordNo: 'SF20261100000020' }
  ]
}

const clone = (v) => JSON.parse(JSON.stringify(v))

function userByToken(token) {
  const name = String(token || '').replace('mock-token-', '')
  const u = db.users.find((x) => x.username === name)
  if (!u) return null
  return { id: u.username, name: u.name, no: u.no, dept: u.dept, roleCode: u.role, roleName: ROLE_LABEL[u.role], perms: PERMS[u.role].slice() }
}

function delay(data) {
  return new Promise((resolve) => setTimeout(() => resolve(clone(data)), 350))
}

const fail = (message, code = 400) =>
  new Promise((_, reject) => setTimeout(() => reject(Object.assign(new Error(message), { code })), 350))

export async function mockRequest(method, path, { params = {}, data = {}, token } = {}) {
  const url = path.split('?')[0]

  // 登录：后端应返回 token 与用户信息（含权限码）
  if (method === 'POST' && url === '/auth/login') {
    const u = db.users.find((x) => x.username === data.username && x.password === data.password)
    if (!u) return fail('账号或密码不正确', 401)
    const user = userByToken('mock-token-' + u.username)
    return delay({ token: 'mock-token-' + u.username, user })
  }
  if (method === 'GET' && url === '/auth/me') {
    const user = userByToken(token)
    return user ? delay({ user }) : fail('登录状态已过期，请重新登录', 401)
  }
  if (method === 'POST' && url === '/auth/logout') return delay({ ok: true })

  const me = userByToken(token)
  if (!me) return fail('登录状态已过期，请重新登录', 401)

  if (method === 'GET' && url === '/dashboard') {
    if (me.roleCode === 'student') {
      const unpaid = db.bills.filter((b) => b.username === me.id && b.status === '待缴')
      return delay({
        cards: [
          { label: '待缴账单', value: unpaid.length + ' 笔', hint: '合计 ' + unpaid.reduce((s, b) => s + b.amount, 0).toFixed(2) + ' 元' },
          { label: '我的申请', value: db.documents.filter((d) => d.username === me.id).length + ' 笔', hint: '含奖助与退费' },
          { label: '本学期已缴', value: '300.00 元', hint: '教材代收费' }
        ],
        todos: [
          { id: 'B001', title: '学费（2026—2027 学年）', amount: 4800, due: '2026-12-10', kind: '缴费' },
          { id: 'B002', title: '住宿费（2026—2027 学年）', amount: 1200, due: '2026-12-10', kind: '缴费' }
        ]
      })
    }
    if (me.roleCode === 'teacher') {
      return delay({
        cards: [
          { label: '我的报销单', value: db.documents.filter((d) => d.username === me.id && d.type === '01').length + ' 笔', hint: '含在途与已退回' },
          { label: '本月实发', value: '4,577.40 元', hint: '批次 FF20261101' },
          { label: '待缴账单', value: '0 笔', hint: '教职工无学生账单' }
        ],
        todos: [{ id: 'R202600000000109', title: '报销单已退回：附件缺签批扫描件', amount: 560, due: '2026-11-20', kind: '退回' }]
      })
    }
    if (me.roleCode === 'dept') {
      const pending = db.documents.filter((d) => d.status === '待签批')
      const budgetPending = db.budgetApplications.filter((a) => a.dept === me.dept && a.status === '待审核')
      return delay({
        cards: [
          { label: '待我签批', value: pending.length + ' 笔', hint: '按金额判断级别' },
          { label: '本月实发', value: '4,577.40 元', hint: '批次 FF20261101' },
          { label: '部门在途', value: '2 笔', hint: '报销与奖助' },
          { label: '预算待审', value: budgetPending.length + ' 笔', hint: '预算账号申请' }
        ],
        todos: [
          ...pending.map((d) => ({ id: d.id, title: d.summary, amount: d.amount, due: d.createdAt, kind: '签批' })),
          ...budgetPending.map((a) => ({ id: a.id, title: '预算账号申请：' + a.projectName, amount: a.quota, due: a.createdAt, kind: '预算申请' }))
        ]
      })
    }
    if (me.roleCode === 'finance' || me.roleCode === 'admin') {
      const budgetPending = me.roleCode === 'finance'
        ? db.budgetApplications.filter((a) => a.status === '待审核')
        : []
      return delay({
        cards: [
          { label: '待审核', value: db.documents.filter((d) => d.status === '待审核').length + ' 笔', hint: '报销与奖助' },
          { label: '待核销到账', value: db.recon.filter((r) => r.result !== '已匹配').length + ' 笔', hint: '差异需处理' },
          {
            label: '预算账号', value: db.accounts.length + ' 个',
            hint: '冻结 1 个' + (budgetPending.length ? ' · 待审 ' + budgetPending.length + ' 笔' : '')
          }
        ],
        todos: [
          ...db.documents.filter((d) => d.status === '待审核').map((d) => ({ id: d.id, title: d.summary, amount: d.amount, due: d.createdAt, kind: '审核' })),
          ...budgetPending.map((a) => ({ id: a.id, title: '预算账号申请：' + a.projectName, amount: a.quota, due: a.createdAt, kind: '预算审核' }))
        ]
      })
    }
  }

  if (method === 'GET' && url === '/bills') {
    const list = db.bills.filter((b) => b.username === me.id)
    return delay(params.status ? list.filter((b) => b.status === params.status) : list)
  }

  if (method === 'POST' && url.startsWith('/bills/') && url.endsWith('/pay')) {
    const id = url.split('/')[2]
    const bill = db.bills.find((b) => b.id === id && b.username === me.id)
    if (!bill) return fail('账单不存在或不属于当前用户', 404)
    if (bill.status === '已缴') return fail('该账单已缴清，不能重复缴费')
    bill.status = '已缴'
    const payNo = 'SF202611' + String(db.payments.length + 1).padStart(8, '0')
    bill.payNo = payNo
    db.payments.push({
      id: 'P' + payNo, username: me.id, no: payNo, item: bill.item, amount: bill.amount,
      channel: data.channel || '线上支付', time: '2026-11-23 17:30', status: '已到账'
    })
    return delay({ payNo, amount: bill.amount })
  }

  if (method === 'GET' && url === '/payments') {
    const list = me.roleCode === 'finance' || me.roleCode === 'admin'
      ? db.payments
      : db.payments.filter((p) => p.username === me.id)
    return delay(list)
  }

  if (method === 'GET' && url === '/documents') {
    let list = db.documents
    if (!['finance', 'admin'].includes(me.roleCode)) list = list.filter((d) => d.username === me.id)
    if (params.type) list = list.filter((d) => d.type === params.type)
    if (params.status) list = list.filter((d) => d.status === params.status)
    return delay(list)
  }

  if (method === 'GET' && url.startsWith('/documents/')) {
    const id = url.split('/')[2]
    const doc = db.documents.find((d) => d.id === id)
    if (!doc) return fail('单据不存在', 404)
    return delay(doc)
  }

  if (method === 'POST' && url === '/documents') {
    const id = (data.type === '02' ? 'A' : 'R') + '2026' + String(1000 + db.documents.length).padStart(11, '0')
    const doc = {
      id, username: me.id, type: data.type, applicant: me.name, applicantNo: me.no,
      dept: data.dept || '', summary: data.summary, amount: data.amount,
      account: data.account || '', inboundNo: data.inboundNo || '', invoiceNo: data.invoiceNo || '',
      assetAmount: data.assetAmount ?? null, status: '草稿', createdAt: '2026-11-23 17:35',
      history: [{ node: '创建单据', by: me.name, time: '2026-11-23 17:35', opinion: '' }]
    }
    db.documents.unshift(doc)
    return delay(doc)
  }

  if (method === 'POST' && url.endsWith('/submit')) {
    const id = url.split('/')[2]
    const doc = db.documents.find((d) => d.id === id)
    if (!doc) return fail('单据不存在', 404)
    if (doc.status !== '草稿') return fail('只有草稿可以提交')
    doc.status = '待签批'
    doc.history.push({ node: '提交受理', by: me.name, time: '2026-11-23 17:38', opinion: '' })
    return delay(doc)
  }

  if (method === 'POST' && url.endsWith('/withdraw')) {
    const id = url.split('/')[2]
    const doc = db.documents.find((d) => d.id === id)
    if (!doc) return fail('单据不存在', 404)
    if (!['草稿', '待签批'].includes(doc.status)) return fail('当前状态不可撤回')
    doc.status = '已作废'
    doc.history.push({ node: '申请人撤回', by: me.name, time: '2026-11-23 17:39', opinion: '申请人主动撤回' })
    return delay(doc)
  }

  if (method === 'GET' && url === '/approvals') {
    if (!me.perms.includes('approve.dept')) return fail('无签批权限', 403)
    return delay(db.documents.filter((d) => d.status === '待签批'))
  }

  if (method === 'POST' && url.startsWith('/approvals/')) {
    const id = url.split('/')[2]
    const doc = db.documents.find((d) => d.id === id)
    if (!doc) return fail('单据不存在', 404)
    doc.status = data.action === 'pass' ? '待审核' : '已退回'
    doc.history.push({ node: '部门签批', by: me.name, time: '2026-11-23 17:40', opinion: data.comment || '' })
    return delay(doc)
  }

  if (method === 'GET' && url === '/reviews') {
    if (!me.perms.includes('review.finance')) return fail('无审核权限', 403)
    return delay(db.documents.filter((d) => d.status === '待审核'))
  }

  if (method === 'POST' && url.startsWith('/reviews/')) {
    const id = url.split('/')[2]
    const doc = db.documents.find((d) => d.id === id)
    if (!doc) return fail('单据不存在', 404)
    doc.status = data.action === 'pass' ? '待制单' : '已退回'
    doc.history.push({ node: '财务审核', by: me.name, time: '2026-11-23 17:45', opinion: data.comment || '' })
    return delay(doc)
  }

  if (method === 'GET' && url === '/payslips') {
    if (!me.perms.includes('payslip.read')) return fail('无工资条查看权限', 403)
    const list = db.payslips.filter((p) => p.username === me.id)
    return delay(params.month ? list.filter((p) => p.month === params.month) : list)
  }

  if (method === 'GET' && url === '/ledger/applications') {
    if (!['ledger.apply', 'ledger.review', 'ledger.read'].some((p) => me.perms.includes(p))) {
      return fail('无预算申请查询权限', 403)
    }
    let list = db.budgetApplications
    if (me.roleCode === 'dept') list = list.filter((a) => a.dept === me.dept)
    if (params.status) list = list.filter((a) => a.status === params.status)
    return delay(list)
  }

  if (method === 'POST' && url === '/ledger/applications') {
    if (!me.perms.includes('ledger.apply')) return fail('无预算建账申请权限', 403)
    const year = Number(data.year || 2027)
    const project = String(data.project || '').trim().padStart(2, '0')
    const projectName = String(data.projectName || '').trim()
    const reason = String(data.reason || '').trim()
    const quota = Number(data.quota || 0)
    if (!projectName || !reason) return fail('请填写项目名称与申请理由')
    if (quota < 0) return fail('申请额度不得为负数')
    if (db.budgetApplications.some((a) => a.unit === me.dept && a.year === year && a.project === project && a.status === '待审核')) {
      return fail('该单位该年度该项目已有待审核申请')
    }
    if (db.accounts.some((a) => a.unit === me.dept && a.project === project && String(a.code).startsWith('YS' + year))) {
      return fail('该单位该年度该项目已建账')
    }
    const id = 'BA2026' + String(db.budgetApplications.length + 1).padStart(6, '0')
    const app = {
      id, applicant: me.name, applicantNo: me.no, dept: me.dept, unit: me.dept,
      year, project, projectName, quota, reason, status: '待审核', accountCode: '',
      createdAt: '2026-11-25 16:10', reviewedBy: '', reviewedAt: '', reviewOpinion: '',
      history: [{ node: '提交申请', by: me.name, time: '2026-11-25 16:10', opinion: '' }]
    }
    db.budgetApplications.unshift(app)
    return delay(app)
  }

  if (method === 'POST' && url.startsWith('/ledger/applications/') && url.endsWith('/review')) {
    if (!me.perms.includes('ledger.review')) return fail('无预算审核权限', 403)
    const id = url.split('/')[3]
    const app = db.budgetApplications.find((a) => a.id === id)
    if (!app) return fail('预算账号申请不存在', 404)
    if (app.status !== '待审核') return fail('该申请已审核，不能重复处理')
    const opinion = String(data.opinion || '').trim()
    if (data.action === 'back' && !opinion) return fail('退回时必须填写审核意见')
    if (data.action === 'pass') {
      if (db.accounts.some((a) => a.unit === app.unit && a.project === app.project && String(a.code).startsWith('YS' + app.year))) {
        return fail('该单位该年度该项目已建账，不能重复生成账号')
      }
      const existing = db.accounts.filter((a) => a.unit === app.unit && String(a.code).length === 16)
      if (!existing.length) return fail('该单位尚未配置预算账号编码段，无法生成账号')
      const unitCode = existing[0].code.slice(6, 12)
      const prefix = 'YS' + app.year + unitCode
      let seq = db.accounts.filter((a) => String(a.code).startsWith(prefix)).length + 1
      let code = prefix + String(seq).padStart(4, '0')
      while (db.accounts.some((a) => a.code === code)) {
        seq += 1
        code = prefix + String(seq).padStart(4, '0')
      }
      app.status = '已通过'
      app.accountCode = code
      app.reviewedBy = me.name
      app.reviewedAt = '2026-11-25 16:12'
      app.reviewOpinion = opinion || '同意建账'
      app.history.push({ node: '财务审核', by: me.name, time: '2026-11-25 16:12', opinion: app.reviewOpinion })
      app.history.push({ node: '建账完成', by: me.name, time: '2026-11-25 16:12', opinion: '生成预算账号 ' + code })
      db.accounts.push({
        code, unit: app.unit, project: app.project, quota: app.quota, used: 0, balance: app.quota,
        status: app.quota > 0 ? '正常' : '冻结', date: '2026-11-25'
      })
    } else if (data.action === 'back') {
      app.status = '已退回'
      app.reviewedBy = me.name
      app.reviewedAt = '2026-11-25 16:12'
      app.reviewOpinion = opinion
      app.history.push({ node: '财务审核', by: me.name, time: '2026-11-25 16:12', opinion })
    } else {
      return fail('审核结论只能是 pass 或 back')
    }
    return delay(app)
  }

  if (method === 'GET' && url === '/ledger/accounts') {
    if (!me.perms.includes('ledger.read')) return fail('无台账查询权限', 403)
    return delay(db.accounts)
  }

  if (method === 'GET' && url === '/ledger/recon') {
    if (!me.perms.includes('recon.write')) return fail('无对账权限', 403)
    return delay(db.recon)
  }

  if (method === 'POST' && url.startsWith('/ledger/recon/')) {
    const id = url.split('/')[2]
    const row = db.recon.find((r) => r.id === id)
    if (!row) return fail('流水不存在', 404)
    row.result = '已匹配'
    row.recordNo = data.recordNo || 'SF2026110099'
    return delay(row)
  }

  if (method === 'GET' && url === '/admin/users') {
    if (!me.perms.includes('admin.user')) return fail('无用户管理权限', 403)
    return delay(
      db.users.map((u) => ({
        username: u.username, name: u.name, no: u.no, dept: u.dept,
        roleCode: u.role, roleName: ROLE_LABEL[u.role], perms: PERMS[u.role]
      }))
    )
  }

  return fail('接口未实现：' + method + ' ' + url, 404)
}
