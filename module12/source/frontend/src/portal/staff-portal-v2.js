import { api } from '../clinic'
import { clinicHref, localHref } from './paths'
import { sessionKey } from './session'

(() => {
  const assetRoot = clinicHref('/assets/')
  const VERSION = '2026-11-27-20'
  const ICONS = {
    home: '<path d="M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8"/><path d="M3 10a2 2 0 0 1 .709-1.528l7-5.999a2 2 0 0 1 2.582 0l7 5.999A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/>',
    calendar: '<path d="M8 2v4"/><path d="M16 2v4"/><rect width="18" height="18" x="3" y="4" rx="2"/><path d="M3 10h18"/>',
    users: '<path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/>',
    file: '<path d="M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z"/><path d="M14 2v4a2 2 0 0 0 2 2h4"/><path d="M8 13h8"/><path d="M8 17h6"/>',
    clipboard: '<rect width="8" height="4" x="8" y="2" rx="1"/><path d="M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2"/><path d="M8 11h8"/><path d="M8 15h5"/>',
    heart: '<path d="M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z"/><path d="M3.22 12H9.5l.5-1 2 4.5 2-7 1.5 3.5h5.27"/>',
    chart: '<path d="M3 3v18h18"/><path d="m19 9-5 5-4-4-3 3"/>',
    stethoscope: '<path d="M4 3v6a4 4 0 0 0 8 0V3"/><path d="M8 13v3a5 5 0 0 0 10 0v-1"/><circle cx="18" cy="10" r="2"/>',
    pill: '<path d="m10.5 20.5 10-10a4.95 4.95 0 1 0-7-7l-10 10a4.95 4.95 0 1 0 7 7Z"/><path d="m8.5 8.5 7 7"/>',
    package: '<path d="m7.5 4.27 9 5.15"/><path d="M21 8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16Z"/><path d="m3.3 7 8.7 5 8.7-5"/><path d="M12 22V12"/>',
    truck: '<path d="M14 18V6a2 2 0 0 0-2-2H4a2 2 0 0 0-2 2v11a1 1 0 0 0 1 1h2"/><path d="M15 18H9"/><path d="M19 18h2a1 1 0 0 0 1-1v-3.65a1 1 0 0 0-.22-.624l-3.48-4.35A1 1 0 0 0 17.52 8H14"/><circle cx="17" cy="18" r="2"/><circle cx="7" cy="18" r="2"/>',
    wallet: '<path d="M19 7V4a1 1 0 0 0-1-1H5a2 2 0 0 0 0 4h15a1 1 0 0 1 1 1v4h-3a2 2 0 0 0 0 4h3a1 1 0 0 0 1-1v-2a1 1 0 0 0-1-1"/><path d="M3 5v14a2 2 0 0 0 2 2h15a1 1 0 0 0 1-1v-4"/>',
    shield: '<path d="M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z"/>',
    key: '<path d="m15.5 7.5 2.3 2.3a1 1 0 0 0 1.4 0l2.1-2.1a1 1 0 0 0 0-1.4L19 4"/><path d="m21 2-9.6 9.6"/><circle cx="7.5" cy="15.5" r="5.5"/>',
    swap: '<path d="M8 3 4 7l4 4"/><path d="M4 7h16"/><path d="m16 21 4-4-4-4"/><path d="M20 17H4"/>',
    clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
    search: '<circle cx="11" cy="11" r="8"/><path d="m21 21-4.3-4.3"/>',
    plus: '<path d="M5 12h14"/><path d="M12 5v14"/>',
    check: '<path d="M20 6 9 17l-5-5"/>',
    x: '<path d="M18 6 6 18"/><path d="m6 6 12 12"/>',
    alert: '<path d="m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3"/><path d="M12 9v4"/><path d="M12 17h.01"/>',
    box: '<path d="M21 8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16Z"/><path d="m3.3 7 8.7 5 8.7-5"/><path d="M12 22V12"/>',
    note: '<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8Z"/><path d="M14 2v6h6"/><path d="M8 13h8"/><path d="M8 17h5"/>',
    chevron: '<path d="m9 18 6-6-6-6"/>',
  }
  const svg = (name, size = 18) =>
    `<svg viewBox="0 0 24 24" width="${size}" height="${size}" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${ICONS[name] || ''}</svg>`

  const esc = (value) =>
    String(value ?? '').replace(/[&<>"']/g, (char) =>
      ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[char])

  const money = (cents) => `¥${(Number(cents || 0) / 100).toFixed(2)}`
  const dateTime = (ms) => {
    const date = new Date(ms)
    const pad = (value) => String(value).padStart(2, '0')
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
  }
  const today = () => {
    const date = new Date()
    const pad = (value) => String(value).padStart(2, '0')
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
  }
  const plusDays = (days) => {
    const date = new Date()
    date.setDate(date.getDate() + days)
    const pad = (value) => String(value).padStart(2, '0')
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
  }
  const greeting = () => {
    const hour = new Date().getHours()
    if (hour < 6) return '夜深了'
    if (hour < 11) return '早上好'
    if (hour < 13) return '中午好'
    if (hour < 18) return '下午好'
    return '晚上好'
  }

  const SUPPLIERS = [
    { name: '国药控股北京有限公司', contact: '李文浩', phone: '010-8000 1001' },
    { name: '华润医药商业集团', contact: '王思睿', phone: '010-8000 1002' },
    { name: '九州通医药集团', contact: '赵清宁', phone: '010-8000 1003' },
  ]
  const supplierFor = (drug) => {
    let hash = 0
    for (const char of String(drug?.id || '')) hash = (hash * 31 + char.charCodeAt(0)) % 997
    return SUPPLIERS[hash % SUPPLIERS.length]
  }

  let ctx = null
  let sideEl = null
  let mainEl = null
  let currentKey = ''
  let renderSeq = 0
  let pollTimer = null
  let toastTimer = null
  let auditState = null
  let booting = false
  let clickBound = false
  let openGroup = ''
  let contextToken = ''
  let refreshTimer = null
  let contextRefreshing = false
  let teamMembers = []

  const path = () => localHref(location.pathname).replace(/\/+$/, '') || '/'
  const panel = () => new URLSearchParams(location.search).get('panel') || ''
  const isStaffArea = () => path() === '/staff' || path().startsWith('/staff/')
  const has = (permission) => Boolean(ctx?.permissions?.includes(permission))
  const permissionLabel = (permission) => ctx?.permission_labels?.[permission] || permission

  const PERMISSION_PAGE = {
    '/staff/visits': 'clinical',
    '/staff/patients': 'clinical',
    '/staff/records': 'clinical',
    '/staff/orders': 'clinical',
    '/staff/checks': 'clinical',
    '/staff/profiles': 'clinical',
    '/staff/statistics': 'clinical',
    '/staff/exams': 'clinical',
    '/staff/vaccinations': 'clinical',
    '/staff/dispense': 'dispense',
    '/staff/billing': 'billing',
    '/staff/schedule': 'operations',
  }
  const PANEL_PERMISSION = {
    pharmacy: 'pharmacy_view',
    approvals: 'approvals',
    audit: 'audit',
    team: 'team',
    permissions: null,
  }

  function pageAllowed() {
    const currentPanel = panel()
    if (path() === '/staff') {
      return currentPanel ? !PANEL_PERMISSION[currentPanel] || has(PANEL_PERMISSION[currentPanel]) : true
    }
    const required = PERMISSION_PAGE[path()]
    return !required || has(required)
  }

  function toast(message, type = 'ok') {
    document.querySelector('.sp-toast')?.remove()
    const el = document.createElement('div')
    el.className = `sp-toast is-${type}`
    el.textContent = message
    document.body.append(el)
    window.clearTimeout(toastTimer)
    toastTimer = window.setTimeout(() => el.remove(), 2600)
  }

  function navLink(href, icon, label, active) {
    return `<a href="${clinicHref(href)}" class="sp-nav-link${active ? ' is-active' : ''}">${svg(icon, 19)}<span>${label}</span></a>`
  }

  function sideSummary() {
    if (!ctx) return ''
    const counts = ctx.counts || {}
    const config =
      ctx.role === 'admin'
        ? {
            label: '待办提醒',
            value: `待审批 ${counts.pendingApprovals || 0} 条`,
            hint: `审计预警 ${counts.auditAlerts || 0} 条`,
            href: '/staff?panel=approvals',
            action: '去审批',
          }
        : ctx.role === 'doctor'
          ? {
              label: '今日工作',
              value: `门诊 ${counts.todayVisits || 0} 人`,
              hint: `待发药 ${counts.pendingDispense || 0} 张`,
              href: '/staff/visits',
              action: '去接诊',
            }
          : ctx.role === 'pharmacy_manager'
            ? {
                label: '药库提醒',
                value: `低库存 ${counts.lowStock || 0} 种`,
                hint: `待收货 ${counts.pendingPurchases || 0} 单`,
                href: '/staff?panel=pharmacy',
                action: '去补货',
              }
            : ctx.role === 'pharmacist'
              ? {
                  label: '发药提醒',
                  value: `待发药 ${counts.pendingDispense || 0} 张`,
                  hint: '按处方核对后发药',
                  href: '/staff/dispense',
                  action: '去发药',
                }
              : {
                  label: '收费窗口',
                  value: `待结算 ${counts.pendingBilling || 0} 人`,
                  hint: `待退费 ${counts.pendingRefunds || 0} 张`,
                  href: '/staff/billing?queue=pending',
                  action: '去收费',
                }
    return `<a href="${clinicHref(config.href)}" class="sp-side-summary">
      <span class="sp-summary-label">${esc(config.label)}</span>
      <strong>${esc(config.value)}</strong>
      <small>${esc(config.hint)}</small>
      <span class="sp-summary-action">${esc(config.action)} →</span>
    </a>`
  }

  function defaultGroupFor() {
    if (!ctx) return ''
    const currentPanel = panel()
    if (path() === '/staff') {
      if (currentPanel === 'pharmacy') return 'pharmacy'
      if (['approvals', 'audit', 'team'].includes(currentPanel)) return 'system'
      if (currentPanel === 'permissions') return ''
      if (ctx.role === 'admin') return 'system'
      if (ctx.role === 'doctor') return 'clinical'
      if (['pharmacy_manager', 'pharmacist'].includes(ctx.role)) return 'pharmacy'
      return ''
    }
    if (path() === '/staff/dispense') return 'pharmacy'
    if (
      ['/staff/visits', '/staff/patients', '/staff/records', '/staff/orders', '/staff/checks', '/staff/profiles', '/staff/statistics', '/staff/exams'].includes(
        path(),
      )
    ) {
      return 'clinical'
    }
    return ''
  }

  function sideHtml() {
    if (!ctx) return ''
    const currentPanel = panel()
    const activeExisting = (href) => path() === href
    const activePanel = (name) => path() === '/staff' && currentPanel === name
    const dashboardActive = path() === '/staff' && !currentPanel

    const groups = []
    if (has('clinical')) {
      groups.push({
        id: 'clinical',
        label: '诊疗工作',
        icon: 'stethoscope',
        items: [
          ['/staff/visits', 'stethoscope', '今日接诊', activeExisting('/staff/visits')],
          ['/staff/patients', 'users', '患者列表', activeExisting('/staff/patients')],
          ['/staff/records', 'file', '病历书写', activeExisting('/staff/records')],
          ['/staff/orders', 'clipboard', '医嘱管理', activeExisting('/staff/orders')],
          ['/staff/checks', 'note', '检查申请', activeExisting('/staff/checks')],
          ['/staff/profiles', 'heart', '健康档案', activeExisting('/staff/profiles')],
          ['/staff/statistics', 'chart', '科室统计', activeExisting('/staff/statistics')],
          ['/staff/exams', 'clipboard', '体检录入', activeExisting('/staff/exams')],
          ['/staff/vaccinations', 'heart', '接种登记', activeExisting('/staff/vaccinations')],
        ],
      })
    }
    if (has('pharmacy_view') || has('dispense')) {
      const items = []
      if (has('pharmacy_view')) items.push(['/staff?panel=pharmacy', 'pill', '药库工作台', activePanel('pharmacy')])
      if (has('dispense')) items.push(['/staff/dispense', 'box', '发药出库', activeExisting('/staff/dispense')])
      groups.push({ id: 'pharmacy', label: '药房管理', icon: 'pill', items })
    }
    if (has('billing')) {
      groups.push({
        id: 'billing',
        label: '收费工作',
        icon: 'wallet',
        items: [['/staff/billing', 'wallet', '收费结算', activeExisting('/staff/billing')]],
      })
    }
    if (has('operations')) {
      groups.push({
        id: 'operations',
        label: '运营管理',
        icon: 'calendar',
        items: [['/staff/schedule', 'calendar', '排班发号源', activeExisting('/staff/schedule')]],
      })
    }
    if (has('approvals') || has('audit') || has('team')) {
      const items = []
      if (has('approvals')) items.push(['/staff?panel=approvals', 'key', '权限审批', activePanel('approvals')])
      if (has('audit')) items.push(['/staff?panel=audit', 'shield', '操作审计', activePanel('audit')])
      if (has('team')) items.push(['/staff?panel=team', 'users', '工作人员', activePanel('team')])
      groups.push({ id: 'system', label: '系统管理', icon: 'shield', items })
    }

    const blocks = [
      `<div class="sp-nav-block"><a href="${clinicHref('/staff')}" class="${dashboardActive ? 'sp-nav-link is-active' : 'sp-nav-link'}">${svg('home', 19)}<span>工作台</span></a></div>`,
      `<div class="sp-nav-block"><a href="${clinicHref('/staff')}?panel=permissions" class="${activePanel('permissions') ? 'sp-nav-link is-active' : 'sp-nav-link'}">${svg('key', 19)}<span>权限申请</span></a></div>`,
    ]

    for (const group of groups) {
      const active = group.items.some((item) => item[3])
      if (group.items.length === 1) {
        const [href, icon, label, isActive] = group.items[0]
        blocks.push(`<div class="sp-nav-block">
          <p class="sp-nav-caption"><span class="sp-caption-icon">${svg(group.icon, 13)}</span>${group.label}</p>
          <a href="${clinicHref(href)}" class="${isActive ? 'sp-nav-link is-active' : 'sp-nav-link'}">${svg(icon, 19)}<span>${label}</span></a>
        </div>`)
        continue
      }
      const expanded = openGroup === group.id
      blocks.push(`<div class="sp-nav-block">
        <button type="button" class="sp-group-toggle${expanded ? ' is-open' : ''}${active ? ' is-current' : ''}" data-group-toggle="${group.id}" aria-expanded="${expanded}">
          <span class="sp-group-icon">${svg(group.icon, 15)}</span>
          <span class="sp-group-label">${group.label}</span>
          <span class="sp-group-count">${group.items.length}</span>
          <span class="sp-group-chevron">${svg('chevron', 13)}</span>
        </button>
        <div class="sp-group-body"${expanded ? '' : ' hidden'}>
          ${group.items.map(([href, icon, label, isActive]) => `<a href="${clinicHref(href)}" class="${isActive ? 'sp-nav-link is-active' : 'sp-nav-link'}">${svg(icon, 17)}<span>${label}</span></a>`).join('')}
        </div>
      </div>`)
    }

    return `<div class="sp-side-inner">
      <nav class="sp-nav" aria-label="工作人员导航">${blocks.join('')}</nav>
      ${sideSummary()}
      <div class="sp-side-user">
        <span class="sp-side-avatar">${esc((ctx.user?.name || '员').slice(0, 1))}</span>
        <div class="sp-side-meta">
          <strong>${esc(ctx.user?.name || '')}</strong>
          <small>${esc(ctx.role_label)} · ${esc(ctx.department || '')}</small>
        </div>
      </div>
    </div>`
  }

  function ensureBrandIdentity() {
    const brand = document.querySelector('.portal-top .portal-brand')
    if (!brand || brand.classList.contains('sp-ustb-brand')) return
    brand.classList.add('sp-ustb-brand')
    brand.innerHTML = `<img class="sp-ustb-seal" src="${assetRoot}seal-Dlpkz0CR.webp" alt="北京科技大学校徽" /><span class="sp-ustb-brand-text">北京科技大学校医院</span>`
  }

  function ensureTopChip() {
    ensureBrandIdentity()
    const actions = document.querySelector('.portal-top-actions')
    if (!actions || !ctx) return
    let chip = actions.querySelector('.sp-top-role')
    if (!chip) {
      chip = document.createElement('span')
      chip.className = 'sp-top-role'
      const logout = actions.querySelector('.logout-button')
      if (logout) actions.insertBefore(chip, logout)
      else actions.append(chip)
    }
    chip.innerHTML = `<span class="sp-role-dot"></span>${esc(ctx.role_label)}`
    const clinic = document.querySelector('.portal-clinic-label')
    if (clinic) clinic.textContent = ctx.department || ctx.role_label
    const call = document.querySelector('.call-number')
    if (call) call.style.display = ctx.role === 'doctor' ? '' : 'none'
  }

  const STAFF_PAGE_BANNERS = {
    '/staff/visits': { img: 'ustb-stadium.jpg', title: '今日接诊', desc: '查看候诊队列、患者信息和接诊进度' },
    '/staff/patients': { img: 'ustb-hongboyuan.jpg', title: '患者列表', desc: '查找患者档案和历次就诊记录' },
    '/staff/records': { img: 'ustb-gym-close.jpg', title: '病历书写', desc: '记录病史、诊断和处理意见' },
    '/staff/orders': { img: 'ustb-hongboyuan.jpg', title: '医嘱管理', desc: '开具和管理患者医嘱' },
    '/staff/checks': { img: 'ustb-stadium.jpg', title: '检查申请', desc: '为患者申请检验检查项目' },
    '/staff/profiles': { img: 'ustb-main-building.jpg', title: '健康档案', desc: '维护学生健康档案和体检数据' },
    '/staff/statistics': { img: 'ustb-stadium.jpg', title: '科室统计', desc: '查看门诊和科室业务统计' },
    '/staff/exams': { img: 'ustb-gym-close.jpg', title: '体检录入', desc: '录入学生体检结果和医生建议' },
    '/staff/vaccinations': { img: 'ustb-gym-close.jpg', title: '接种登记', desc: '核对学生预约并登记接种结果' },
    '/staff/billing': { img: 'ustb-hongboyuan.jpg', title: '收费结算', desc: '查询待结算费用和收费记录' },
    '/staff/schedule': { img: 'ustb-stadium.jpg', title: '排班与号源', desc: '维护门诊排班和可预约号源' },
    '/staff/dispense': { img: 'ustb-gym-close.jpg', title: '发药出库', desc: '按处方核对药品并完成发药' },
  }

  function ensureOldPageBanner() {
    if (document.querySelector('.sp-main')) return
    const main = document.querySelector('.portal-main')
    if (!main) return
    const currentPath = path()
    const info = STAFF_PAGE_BANNERS[currentPath]
    if (!info) return
    const current = main.querySelector('.sp-old-banner')
    if (current?.dataset.path === currentPath) return
    current?.remove()
    const banner = document.createElement('section')
    banner.className = 'sp-old-banner'
    banner.dataset.path = currentPath
    banner.style.backgroundImage = `linear-gradient(100deg, rgba(4, 33, 55, 0.92), rgba(4, 33, 55, 0.34)), url('${assetRoot}${info.img}')`
    banner.innerHTML = `<div class="sp-old-banner-copy">
      <span>北京科技大学校医院</span>
      <strong>求实鼎新 · 守护校园健康</strong>
      <small>${esc(info.title)} · ${esc(info.desc)}</small>
    </div>
    <img src="${assetRoot}seal-Dlpkz0CR.webp" alt="北京科技大学校徽" />`
    main.prepend(banner)
  }

  function ensureShell() {
    if (!ctx) return false
    const side = document.querySelector('.portal-side')
    if (!side) return false
    document.body.classList.add('sp-active')
    side.classList.add('sp-side')
    const key = `${path()}|${panel()}`
    if (!side.querySelector('.sp-side-inner')) {
      side.insertAdjacentHTML('beforeend', sideHtml())
    } else {
      const current = side.querySelector('.sp-nav')?.dataset.key
      if (current !== key) {
        const holder = side.querySelector('.sp-side-inner')
        holder.outerHTML = sideHtml()
      }
    }
    side.querySelector('.sp-nav').dataset.key = key
    const holder = side.querySelector('.sp-side-inner')
    if (holder) holder.dataset.key = key
    sideEl = side
    ensureTopChip()
    ensureOldPageBanner()
    return true
  }

  function ensureMain() {
    let el = document.querySelector('.sp-main')
    if (!el) {
      el = document.createElement('main')
      el.className = 'sp-main'
      document.querySelector('.portal-shell.staff')?.append(el)
      el.addEventListener('click', handleMainClick)
      el.addEventListener('submit', handleMainSubmit)
      el.addEventListener('change', handleMainChange)
    }
    mainEl = el
    return el
  }

  function clearMain() {
    document.body.classList.remove('sp-custom')
    document.querySelector('.sp-main')?.remove()
    mainEl = null
  }

  function headerHtml(kicker, title, description, actions = '') {
    return `<header class="sp-page-head">
      <div>
        <span class="sp-kicker">${esc(kicker)}</span>
        <h1>${esc(title)}</h1>
        <p>${esc(description || '')}</p>
      </div>
      ${actions ? `<div class="sp-head-actions">${actions}</div>` : ''}
    </header>`
  }

  function statsHtml(items) {
    return `<section class="sp-stat-grid">${items
      .map((item) => {
        const tag = item.href ? 'a' : 'article'
        return `<${tag} class="sp-stat ${item.tone || ''}"${item.href ? ` href="${esc(clinicHref(item.href))}"` : ''}>
          <span class="sp-stat-icon">${svg(item.icon || 'chart', 20)}</span>
          <div><span>${esc(item.label)}</span><strong>${esc(item.value)}</strong><small>${esc(item.hint || '')}</small></div>
        </${tag}>`
      })
      .join('')}</section>`
  }

  function dashboardHtml() {
    const role = ctx.role
    const counts = ctx.counts || {}
    const roleInfo = ctx.roles.find((entry) => entry.value === role)
    const stats = []
    if (role === 'admin') {
      stats.push(
        { label: '待审批权限', value: counts.pendingApprovals, icon: 'key', tone: 'is-amber', href: '/staff?panel=approvals' },
        { label: '审计预警', value: counts.auditAlerts, icon: 'shield', tone: 'is-red', href: '/staff?panel=audit' },
        { label: '低库存药品', value: counts.lowStock, icon: 'pill', tone: 'is-teal', href: '/staff?panel=pharmacy' },
        { label: '待发药处方', value: counts.pendingDispense, icon: 'box', tone: 'is-blue', href: '/staff/dispense' },
      )
    } else if (role === 'doctor') {
      stats.push(
        { label: '今日待接诊', value: counts.pendingVisits, icon: 'stethoscope', tone: 'is-blue', href: '/staff/visits?task=waiting' },
        { label: '待录入体检', value: counts.pendingExams, icon: 'clipboard', tone: 'is-teal', href: '/staff/exams' },
        { label: '待发布报告', value: counts.pendingReports, icon: 'note', tone: 'is-amber', href: '/staff/checks?task=reports' },
        { label: '我的待审批申请', value: counts.myPending, icon: 'key', href: '/staff?panel=permissions' },
      )
    } else if (role === 'pharmacy_manager') {
      stats.push(
        { label: '低库存药品', value: counts.lowStock, icon: 'alert', tone: 'is-amber', href: '/staff?panel=pharmacy' },
        { label: '待收货采购', value: counts.pendingPurchases, icon: 'truck', tone: 'is-blue', href: '/staff?panel=pharmacy#sp-purchases' },
        { label: '待发药处方', value: counts.pendingDispense || 0, icon: 'box', tone: 'is-teal', hint: '发给发药师' },
        { label: '我的申请', value: counts.myPending || 0, icon: 'key', tone: '', hint: '待审批权限' },
      )
    } else if (role === 'pharmacist') {
      stats.push(
        { label: '待发药处方', value: counts.pendingDispense, icon: 'box', tone: 'is-blue', href: '/staff/dispense' },
        { label: '低库存药品', value: counts.lowStock || 0, icon: 'pill', tone: 'is-amber', hint: '发药时注意库存' },
        { label: '今日门诊', value: counts.todayVisits || 0, icon: 'users', tone: 'is-teal', hint: '今日就诊患者' },
        { label: '我的申请', value: counts.myPending || 0, icon: 'key', tone: '', hint: '待审批权限' },
      )
    } else {
      stats.push(
        { label: '待结算患者', value: counts.pendingBilling, icon: 'wallet', tone: 'is-blue', href: '/staff/billing?queue=pending' },
        { label: '待办理退费', value: counts.pendingRefunds, icon: 'swap', tone: 'is-amber', href: '/staff/billing?queue=refunds' },
        { label: '我的申请', value: counts.myPending || 0, icon: 'key', tone: 'is-amber', hint: '待审批权限' },
        { label: '当前权限', value: ctx.permissions.length, icon: 'shield', tone: '', hint: '已获授权项' },
      )
    }

    const quick = []
    if (has('clinical')) {
      quick.push(['/staff/visits', 'stethoscope', '今日接诊'], ['/staff/orders', 'clipboard', '医嘱管理'], ['/staff/checks', 'note', '检查申请'], ['/staff/exams', 'clipboard', '体检录入'])
    }
    if (['pharmacy_manager', 'pharmacist', 'admin'].includes(role)) {
      quick.push(['/staff?panel=pharmacy', 'pill', '药库工作台'])
      if (has('dispense')) quick.push(['/staff/dispense', 'box', '发药出库'])
    }
    if (has('billing')) quick.push(['/staff/billing', 'wallet', '收费结算'])
    if (has('operations')) quick.push(['/staff/schedule', 'calendar', '排班发号源'])
    if (has('approvals')) quick.push(['/staff?panel=approvals', 'key', '权限审批'])
    if (has('audit')) quick.push(['/staff?panel=audit', 'shield', '操作审计'])
    if (has('team')) quick.push(['/staff?panel=team', 'users', '工作人员'])
    quick.push(['/staff?panel=permissions', 'key', '权限申请'])

    const pending =
      role === 'admin' && counts.pendingApprovals
        ? `有 ${counts.pendingApprovals} 条权限申请待审批`
        : role === 'pharmacy_manager' && counts.lowStock
          ? `有 ${counts.lowStock} 种药品低于库存预警线`
          : role === 'pharmacist' && counts.pendingDispense
            ? `有 ${counts.pendingDispense} 张处方等待发药`
            : ''

    return `${headerHtml(
      '工作台',
      `${greeting()}，${ctx.user?.name || ''}`,
      `${ctx.role_label} · ${ctx.department || ''}`,
    )}
    ${statsHtml(stats)}
    <section class="sp-campus-hero">
      <div class="sp-campus-hero-copy">
        <span class="sp-campus-eyebrow">北京科技大学校医院</span>
        <h2>求实鼎新 · 守护校园健康</h2>
        <p>校园医疗、体检、疫苗接种与健康管理一体化服务</p>
      </div>
      <div class="sp-campus-hero-side">
        <img src="${assetRoot}seal-Dlpkz0CR.webp" alt="北京科技大学校徽" />
        <span>${esc(ctx.role_label)}</span>
        <small>${esc(ctx.department || '')}</small>
      </div>
    </section>
    ${pending ? `<div class="sp-banner">${svg('alert', 18)}<span>${esc(pending)}</span><a href="${clinicHref(role === 'pharmacist' ? '/staff/dispense' : role === 'pharmacy_manager' ? '/staff?panel=pharmacy' : '/staff?panel=approvals')}">去处理 →</a></div>` : ''}
    <div class="sp-dash-grid">
      <section class="sp-card">
        <div class="sp-card-head"><h2>快捷入口</h2><span>${quick.length} 项</span></div>
        <div class="sp-quick">${quick
          .map(
            ([href, icon, label]) => `<a href="${clinicHref(href)}" class="sp-quick-item">
              <span class="sp-quick-icon">${svg(icon, 24)}</span>
              <span>${label}</span>
            </a>`,
          )
          .join('')}</div>
      </section>
      <section class="sp-card">
        <div class="sp-card-head"><h2>我的权限</h2><span>${ctx.permissions.length} 项</span></div>
        <div class="sp-chips">${ctx.permissions
          .map((permission) => `<span class="sp-chip is-perm">${esc(permissionLabel(permission))}</span>`)
          .join('')}</div>
      </section>
      <section class="sp-card sp-role-card">
        <div class="sp-card-head"><h2>当前角色职责</h2><span>${esc(ctx.role_label)}</span></div>
        <p>${esc(roleInfo?.description || '')}</p>
        <div class="sp-role-meta">
          <span>${svg('users', 15)} ${esc(ctx.user?.name || '')}</span>
          <span>${svg('shield', 15)} ${esc(ctx.role_label)}</span>
          <span>${svg('package', 15)} ${esc(ctx.department || '')}</span>
        </div>
      </section>
    </div>`
  }

  function loadingHtml(title = '正在加载') {
    return `${headerHtml('工作台', title, '请稍候…')}<div class="sp-loading"><span class="sp-spinner"></span></div>`
  }

  function pharmacyRows(data) {
    const canReceive = has('inventory')
    const canPurchase = has('purchase')
    const lowRows = (data.lowStock || [])
      .map((drug) => {
        const supplier = supplierFor(drug)
        return `<tr>
          <td><strong>${esc(drug.name)}</strong><small>${esc(drug.code)} · ${esc(drug.specification)}</small></td>
          <td>${esc(drug.stock)} ${esc(drug.unit)}</td>
          <td>${esc(drug.threshold)} ${esc(drug.unit)}</td>
          <td>${esc(supplier.name)}<small>${esc(supplier.contact)}</small></td>
          <td class="sp-actions">
            <button type="button" class="sp-btn sp-btn-light" data-action="contact" data-drug="${esc(drug.id)}">联系供应商</button>
            ${canPurchase ? `<button type="button" class="sp-btn sp-btn-primary" data-action="purchase" data-drug="${esc(drug.id)}">发起采购</button>` : ''}
          </td>
        </tr>`
      })
      .join('')
    const shortageRows = data.shortages.map((drug) => `<tr>
      <td>${esc(drug.name)}</td><td>${esc(drug.stock)} ${esc(drug.unit)}</td><td>${esc(drug.needed)} ${esc(drug.unit)}</td>
      <td>${canPurchase ? `<button type="button" class="sp-btn sp-btn-primary" data-action="purchase" data-drug="${esc(drug.id)}" data-quantity="${drug.needed}">发起采购</button>` : '—'}</td>
    </tr>`).join('')
    const purchaseRows = (data.purchases || [])
      .map((purchase) => `<tr>
        <td><strong>${esc(purchase.drug_name)}</strong><small>${esc(purchase.drug_code || '')} · ${esc(purchase.note || '')}</small></td>
        <td>${esc(purchase.quantity)} ${esc(purchase.unit)}</td>
        <td>${esc(purchase.supplier)}</td>
        <td>${esc(purchase.created_by_name || '')}</td>
        <td>${purchase.status === 'requested' ? '<span class="sp-chip is-warn">待收货</span>' : purchase.status === 'received' ? '<span class="sp-chip is-ok">已入库</span>' : '<span class="sp-chip is-muted">已取消</span>'}</td>
        <td class="sp-actions">${purchase.status === 'requested' ? [
          canReceive ? `<button type="button" class="sp-btn sp-btn-primary" data-action="receive" data-purchase="${esc(purchase.id)}">到货入库</button>` : '',
          canPurchase ? `<button type="button" class="sp-btn sp-btn-light" data-action="cancel-purchase" data-purchase="${esc(purchase.id)}">取消</button>` : '',
        ].join('') : ''}</td>
      </tr>`)
      .join('')
    const batchRows = (data.batches || [])
      .map((batch) => `<tr>
        <td>${esc(batch.name)}</td><td>${esc(batch.code || batch.batch)}<small>生产批号 ${esc(batch.batch)}</small></td><td>${esc(batch.expiry)}</td><td>${esc(batch.quantity)} ${esc(batch.unit)}</td>
      </tr>`)
      .join('')
    const pendingRows = (data.pending || [])
      .map((prescription) => `<tr>
        <td>${esc(prescription.patient_name)}<small>${esc(prescription.campus_id)}</small></td>
        <td>${(prescription.items || []).map((item) => `${esc(item.name)} × ${esc(item.quantity)}`).join('、')}</td>
        <td>${money(prescription.amount)}</td>
        <td><span class="sp-chip is-ok">已收费待发药</span></td>
        <td class="sp-actions"><a class="sp-btn sp-btn-primary" href="${clinicHref('/staff/dispense')}?prescription=${encodeURIComponent(prescription.id)}">去发药</a></td>
      </tr>`)
      .join('')

    if (!canReceive && !canPurchase) {
      return `${headerHtml('药房管理', '药库工作台', '查看药品库存和发药进度')}
        ${statsHtml([
          { label: '待发药处方', value: data.stats?.pendingDispense || 0, icon: 'box', tone: 'is-blue' },
          { label: '药品种类', value: data.stats?.drugs || 0, icon: 'pill', tone: 'is-teal' },
          { label: '低库存', value: data.stats?.lowStock || 0, icon: 'alert', tone: 'is-amber' },
        ])}
        ${has('dispense') ? `<section class="sp-card">
          <div class="sp-card-head"><h2>待发药处方</h2><span>${data.pending?.length || 0} 张</span></div>
          <div class="sp-table-wrap"><table class="sp-table"><thead><tr><th>患者</th><th>药品</th><th>金额</th><th>状态</th><th>操作</th></tr></thead><tbody>${pendingRows || '<tr><td colspan="5" class="sp-empty">暂无待发药处方</td></tr>'}</tbody></table></div>
        </section>` : ''}
        <section class="sp-card">
          <div class="sp-card-head"><h2>库存批次</h2><span>${data.batches?.length || 0} 批</span></div>
          <div class="sp-table-wrap"><table class="sp-table"><thead><tr><th>药品</th><th>批号</th><th>有效期</th><th>数量</th></tr></thead><tbody>${batchRows || '<tr><td colspan="4" class="sp-empty">暂无库存</td></tr>'}</tbody></table></div>
        </section>`
    }

    return `${headerHtml('药房管理', '药库工作台', '库存预警、供应商采购与药品入库')}
      ${statsHtml([
        { label: '药品种类', value: data.stats?.drugs || 0, icon: 'pill', tone: 'is-blue' },
        { label: '低库存药品', value: data.stats?.lowStock || 0, icon: 'alert', tone: 'is-amber' },
        { label: '待收货采购', value: data.stats?.purchasePending || 0, icon: 'truck', tone: 'is-teal' },
        { label: '待发药处方', value: data.stats?.pendingDispense || 0, icon: 'box', tone: '' },
      ])}
      ${canReceive ? `<div class="sp-head-actions sp-panel-actions">
        <button type="button" class="sp-btn sp-btn-primary" data-action="receive-new">${svg('plus', 16)} 新建入库</button>
      </div>` : ''}
      <section class="sp-card">
        <div class="sp-card-head"><h2>处方缺药补货</h2><span>${data.shortages.length} 种</span></div>
        <div class="sp-table-wrap"><table class="sp-table"><thead><tr><th>药品</th><th>可用库存</th><th>仍需补货</th><th>操作</th></tr></thead><tbody>${shortageRows || '<tr><td colspan="4" class="sp-empty">暂无处方缺药需求</td></tr>'}</tbody></table></div>
      </section>
      <section class="sp-card">
        <div class="sp-card-head"><h2>库存预警</h2><span>低于预警线 ${data.lowStock?.length || 0} 种</span></div>
        <div class="sp-table-wrap"><table class="sp-table"><thead><tr><th>药品</th><th>当前库存</th><th>预警线</th><th>供应商</th><th>操作</th></tr></thead><tbody>${lowRows || '<tr><td colspan="5" class="sp-empty">库存充足</td></tr>'}</tbody></table></div>
      </section>
      <section class="sp-card" id="sp-purchases">
        <div class="sp-card-head"><h2>采购单</h2><span>${data.purchases?.length || 0} 单</span></div>
        <div class="sp-table-wrap"><table class="sp-table"><thead><tr><th>药品</th><th>数量</th><th>供应商</th><th>申请人</th><th>状态</th><th>操作</th></tr></thead><tbody>${purchaseRows || '<tr><td colspan="6" class="sp-empty">暂无采购单</td></tr>'}</tbody></table></div>
      </section>
      <section class="sp-card">
        <div class="sp-card-head"><h2>库存批次</h2><span>${data.batches?.length || 0} 批</span></div>
        <div class="sp-table-wrap"><table class="sp-table"><thead><tr><th>药品</th><th>批号</th><th>有效期</th><th>数量</th></tr></thead><tbody>${batchRows || '<tr><td colspan="4" class="sp-empty">暂无库存</td></tr>'}</tbody></table></div>
      </section>`
  }

  function approvalsHtml(requests, team) {
    const pending = requests.filter((request) => request.status === 'pending')
    const rows = requests
      .map((request) => `<tr class="${request.status === 'pending' ? 'is-pending' : ''}">
        <td><strong>${esc(request.name)}</strong><small>${esc(request.role_label)}</small></td>
        <td>${esc(permissionLabel(request.permission))}</td>
        <td class="sp-reason">${esc(request.reason)}</td>
        <td>${dateTime(request.created_at)}</td>
        <td>${request.status === 'pending' ? '<span class="sp-chip is-warn">待审批</span>' : request.status === 'approved' ? '<span class="sp-chip is-ok">已通过</span>' : '<span class="sp-chip is-muted">已驳回</span>'}</td>
        <td class="sp-actions">${request.status === 'pending' ? `<button class="sp-btn sp-btn-primary" data-action="approve" data-request="${esc(request.id)}">通过</button><button class="sp-btn sp-btn-light" data-action="reject" data-request="${esc(request.id)}">驳回</button>` : ''}</td>
      </tr>`)
      .join('')
    const teamRows = team
      .map((member) => `<tr><td><strong>${esc(member.name)}</strong><small>${esc(member.department || '')}</small></td><td>${esc(member.role_label)}</td><td><div class="sp-chips">${member.permissions.map((permission) => `<span class="sp-chip is-perm">${esc(permissionLabel(permission))}</span>`).join('')}</div></td></tr>`)
      .join('')

    return `${headerHtml('系统管理', '权限审批', '审批工作人员权限申请，并查看当前授权情况')}
      ${statsHtml([
        { label: '待审批', value: pending.length, icon: 'key', tone: 'is-amber' },
        { label: '已通过', value: requests.filter((r) => r.status === 'approved').length, icon: 'check', tone: 'is-teal' },
        { label: '已驳回', value: requests.filter((r) => r.status === 'rejected').length, icon: 'x', tone: '' },
        ...(has('team') ? [{ label: '工作人员', value: team.length, icon: 'users', tone: 'is-blue' }] : []),
      ])}
      <section class="sp-card">
        <div class="sp-card-head"><h2>权限申请</h2><span>${requests.length} 条</span></div>
        <div class="sp-table-wrap"><table class="sp-table"><thead><tr><th>申请人</th><th>申请权限</th><th>理由</th><th>提交时间</th><th>状态</th><th>操作</th></tr></thead><tbody>${rows || '<tr><td colspan="6" class="sp-empty">暂无权限申请</td></tr>'}</tbody></table></div>
      </section>
      ${has('team') ? `<section class="sp-card">
        <div class="sp-card-head"><h2>工作人员权限一览</h2><span>${team.length} 人</span></div>
        <div class="sp-table-wrap"><table class="sp-table"><thead><tr><th>工作人员</th><th>角色</th><th>已有权限</th></tr></thead><tbody>${teamRows}</tbody></table></div>
      </section>` : ''}`
  }

  function auditHtml() {
    const rows = auditState?.rows || []
    const filters = auditState?.filters || { outcome: '', reviewed: '' }
    const filtered = rows.filter((row) => {
      if (filters.outcome && row.outcome !== filters.outcome) return false
      if (filters.reviewed === '0' && row.reviewed) return false
      if (filters.reviewed === '1' && !row.reviewed) return false
      return true
    })
    const rowsHtml = filtered
      .map((row) => `<tr class="${row.outcome === 'denied' ? 'is-danger' : ''}">
        <td>${dateTime(row.created_at)}</td>
        <td><strong>${esc(row.name)}</strong><small>${esc(row.role_label)}</small></td>
        <td>${esc(row.action)}</td>
        <td>${esc(row.target)}</td>
        <td class="sp-reason">${esc(row.detail || '—')}</td>
        <td>${row.outcome === 'denied' ? '<span class="sp-chip is-danger">越权</span>' : '<span class="sp-chip is-ok">正常</span>'}</td>
        <td>${row.reviewed ? '<span class="sp-chip is-muted">已复核</span>' : `<button class="sp-btn sp-btn-light" data-action="review" data-audit="${row.id}">标记复核</button>`}</td>
      </tr>`)
      .join('')

    return `${headerHtml('系统管理', '操作审计', '检查工作人员操作和权限使用是否合理')}
      ${statsHtml([
        { label: '审计记录', value: rows.length, icon: 'shield', tone: 'is-blue' },
        { label: '越权尝试', value: rows.filter((r) => r.outcome === 'denied').length, icon: 'alert', tone: 'is-red' },
        { label: '待复核', value: rows.filter((r) => !r.reviewed).length, icon: 'clock', tone: 'is-amber' },
      ])}
      <section class="sp-card">
        <div class="sp-card-head">
          <h2>操作记录</h2>
          <div class="sp-filters">
            <select data-audit-filter="outcome"><option value="">全部结果</option><option value="ok"${filters.outcome === 'ok' ? ' selected' : ''}>正常</option><option value="denied"${filters.outcome === 'denied' ? ' selected' : ''}>越权</option></select>
            <select data-audit-filter="reviewed"><option value="">全部复核状态</option><option value="0"${filters.reviewed === '0' ? ' selected' : ''}>待复核</option><option value="1"${filters.reviewed === '1' ? ' selected' : ''}>已复核</option></select>
          </div>
        </div>
        <div class="sp-table-wrap"><table class="sp-table"><thead><tr><th>时间</th><th>工作人员</th><th>操作</th><th>对象</th><th>详情</th><th>结果</th><th>复核</th></tr></thead><tbody>${rowsHtml || '<tr><td colspan="7" class="sp-empty">暂无审计记录</td></tr>'}</tbody></table></div>
      </section>`
  }

  function teamHtml(team) {
    teamMembers = team
    const rows = team
      .map((member) => `<tr>
        <td><strong>${esc(member.name)}</strong><small>${esc(member.account)}</small></td>
        <td>${esc(member.staff_code)}</td>
        <td><span class="sp-role-label">${esc(member.role_label)}</span></td>
        <td>${esc(member.department || '—')}<small>${esc(member.department_code || '')}</small></td>
        <td>${esc(member.title || '—')}</td>
        <td><div class="sp-chips">${member.permissions.map((permission) => `<span class="sp-chip is-perm">${esc(permissionLabel(permission))}</span>`).join('')}</div></td>
        <td>${ctx.role === 'admin' ? `<div class="sp-team-actions"><button type="button" class="sp-btn" data-action="team-edit" data-account="${esc(member.account)}">编辑</button><button type="button" class="sp-btn" data-action="team-delete" data-account="${esc(member.account)}" ${member.account === ctx.user.account ? 'disabled title="不能删除当前账号"' : ''}>删除</button></div>` : '—'}</td>
      </tr>`)
      .join('')
    return `${headerHtml('系统管理', '工作人员管理', '维护员工账号、岗位角色和所属科室')}
      ${statsHtml([
        { label: '工作人员', value: team.length, icon: 'users', tone: 'is-blue' },
        { label: '角色种类', value: new Set(team.map((member) => member.staff_role)).size, icon: 'shield', tone: 'is-teal' },
      ])}
      <section class="sp-card">
        <div class="sp-card-head"><h2>人员与权限 · ${team.length} 人</h2>${ctx.role === 'admin' ? '<button type="button" class="sp-btn sp-btn-primary" data-action="team-create">创建员工账号</button>' : ''}</div>
        <div class="sp-table-wrap"><table class="sp-table sp-team-table"><thead><tr><th>工作人员 / 身份证号码</th><th>职工编码</th><th>角色</th><th>科室</th><th>职称</th><th>权限</th><th>操作</th></tr></thead><tbody>${rows || '<tr><td colspan="7">暂无工作人员</td></tr>'}</tbody></table></div>
      </section>`
  }

  function permissionsHtml(requests) {
    const available = Object.entries(ctx.permission_labels).filter(([key]) => !ctx.permissions.includes(key))
    const rows = requests
      .map((request) => `<tr>
        <td>${esc(permissionLabel(request.permission))}</td>
        <td class="sp-reason">${esc(request.reason)}</td>
        <td>${dateTime(request.created_at)}</td>
        <td>${request.status === 'pending' ? '<span class="sp-chip is-warn">待审批</span>' : request.status === 'approved' ? '<span class="sp-chip is-ok">已通过</span>' : '<span class="sp-chip is-muted">已驳回</span>'}</td>
        <td>${esc(request.decision_note || '—')}</td>
      </tr>`)
      .join('')
    return `${headerHtml('我的', '权限申请', '当前权限不足时，可提交申请由系统管理员审批')}
      <section class="sp-card">
        <div class="sp-card-head"><h2>当前权限</h2><span>${ctx.permissions.length} 项</span></div>
        <div class="sp-chips">${ctx.permissions.map((permission) => `<span class="sp-chip is-perm">${esc(permissionLabel(permission))}</span>`).join('')}</div>
      </section>
      <section class="sp-card">
        <div class="sp-card-head"><h2>申请新权限</h2></div>
        ${
          available.length
            ? `<form data-form="permission" class="sp-form">
                <label>申请权限<select name="permission" required>${available.map(([key, label]) => `<option value="${key}">${esc(label)}</option>`).join('')}</select></label>
                <label class="sp-form-wide">申请理由<textarea name="reason" rows="3" required maxlength="500" placeholder="说明为什么需要该权限"></textarea></label>
                <button type="submit" class="sp-btn sp-btn-primary">提交申请</button>
              </form>`
            : '<p class="sp-empty">当前已拥有全部权限。</p>'
        }
      </section>
      <section class="sp-card">
        <div class="sp-card-head"><h2>我的申请记录</h2><span>${requests.length} 条</span></div>
        <div class="sp-table-wrap"><table class="sp-table"><thead><tr><th>权限</th><th>理由</th><th>提交时间</th><th>状态</th><th>审批意见</th></tr></thead><tbody>${rows || '<tr><td colspan="5" class="sp-empty">暂无申请记录</td></tr>'}</tbody></table></div>
      </section>`
  }

  async function renderPanel(force = false) {
    if (!mainEl) return
    const currentPanel = panel()
    if (!force && mainEl.dataset.panel === currentPanel && mainEl.dataset.loaded === '1') return
    const seq = ++renderSeq
    mainEl.dataset.panel = currentPanel
    mainEl.dataset.loaded = '0'
    mainEl.innerHTML = loadingHtml()
    try {
      let html
      if (currentPanel === 'pharmacy') {
        const data = await api('/staff/pharmacy/overview')
        if (seq !== renderSeq) return
        window.__spDrugs = data.drugs || []
        window.__spPurchases = data.purchases || []
        html = pharmacyRows(data)
      } else if (currentPanel === 'approvals') {
        const [requests, team] = await Promise.all([
          api('/staff/permission-requests/all'),
          has('team') ? api('/staff/team') : [],
        ])
        if (seq !== renderSeq) return
        html = approvalsHtml(requests, team)
      } else if (currentPanel === 'audit') {
        const rows = await api('/staff/audit')
        if (seq !== renderSeq) return
        auditState = { rows, filters: auditState?.filters || { outcome: '', reviewed: '' } }
        html = auditHtml()
      } else if (currentPanel === 'team') {
        const team = await api('/staff/team')
        if (seq !== renderSeq) return
        html = teamHtml(team)
      } else if (currentPanel === 'permissions') {
        const requests = await api('/staff/permission-requests')
        if (seq !== renderSeq) return
        html = permissionsHtml(requests)
      } else {
        html = dashboardHtml()
      }
      mainEl.innerHTML = html
      mainEl.dataset.loaded = '1'
      if (location.hash === '#sp-purchases') document.getElementById('sp-purchases')?.scrollIntoView()
      else window.scrollTo(0, 0)
    } catch (error) {
      if (seq !== renderSeq) return
      mainEl.innerHTML = `${headerHtml('提示', '页面暂时无法打开', error.message)}<div class="sp-empty">${esc(error.message)}</div>`
    }
  }

  function render(force = false) {
    if (!ctx) return
    // Vue 在首次恢复会话时可能替换容器；恢复附加管理页的挂载点。
    if (path() === '/staff' && !mainEl?.isConnected) force = true
    if (!pageAllowed()) {
      toast('当前身份没有该页面的访问权限', 'warn')
      window.dispatchEvent(new CustomEvent('clinic:navigate', { detail: { path: '/staff', replace: true } }))
      return
    }
    const key = `${path()}|${panel()}`
    document.body.classList.toggle('sp-panel', path() === '/staff' && Boolean(panel()))
    if (!force && key === currentKey) {
      renderSide()
      return
    }
    if (key !== currentKey) {
      openGroup = defaultGroupFor()
    }
    currentKey = key
    renderSide()
    if (path() === '/staff') {
      document.body.classList.add('sp-custom')
      ensureMain()
      renderPanel(force)
    } else {
      clearMain()
      ensureOldPageBanner()
    }
  }

  function renderSide(force = false) {
    const side = document.querySelector('.portal-side')
    if (!side || !ctx) return
    document.body.classList.add('sp-active')
    side.classList.add('sp-side')
    const key = `${path()}|${panel()}`
    let holder = side.querySelector('.sp-side-inner')
    if (!holder) {
      side.insertAdjacentHTML('beforeend', sideHtml())
      holder = side.querySelector('.sp-side-inner')
    } else if (force || holder.dataset.key !== key) {
      holder.outerHTML = sideHtml()
      holder = side.querySelector('.sp-side-inner')
    }
    holder.dataset.key = key
    side.querySelector('.sp-nav')?.classList.add('is-ready')
    side.querySelectorAll('[data-group-toggle]').forEach((button) => {
      button.onclick = () => {
        const group = button.dataset.groupToggle
        openGroup = openGroup === group ? '' : group
        renderSide(true)
      }
    })
    ensureTopChip()
  }

  function closeMobileNav() {
    const toggle = document.querySelector('.nav-toggle')
    if (toggle?.getAttribute('aria-expanded') === 'true') toggle.click()
    const overlay = document.querySelector('.portal-overlay')
    if (overlay && getComputedStyle(overlay).display !== 'none') overlay.click()
  }

  function navigate(href) {
    closeMobileNav()
    window.dispatchEvent(new CustomEvent('clinic:navigate', { detail: { path: href } }))
  }

  function handleDocumentClick(event) {
    if (event.defaultPrevented || event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return
    const element = event.target instanceof Element ? event.target : null
    const link = element?.closest('a[href]')
    if (!link) return
    if (!link.closest('.sp-side-inner') && !link.closest('.sp-main') && !link.closest('.portal-workspace-link')) return
    const href = localHref(link.getAttribute('href') || '')
    if (!href || !href.startsWith('/staff')) return
    event.preventDefault()
    navigate(href)
  }

  function handleMainClick(event) {
    const target = event.target.closest('[data-action]')
    if (!target) return
    const action = target.dataset.action
    if (action === 'team-create') openTeamModal()
    if (action === 'team-edit') openTeamModal(target.dataset.account)
    if (action === 'team-delete') openTeamDelete(target.dataset.account)
    if (action === 'contact') openSupplierModal(target.dataset.drug)
    if (action === 'purchase') openPurchaseModal(target.dataset.drug, Number(target.dataset.quantity))
    if (action === 'receive') openReceiveModal(target.dataset.purchase)
    if (action === 'receive-new') openReceiveModal('')
    if (action === 'cancel-purchase') cancelPurchase(target.dataset.purchase)
    if (action === 'approve' || action === 'reject') openDecisionModal(target.dataset.request, action)
    if (action === 'review') reviewAudit(target.dataset.audit)
  }

  function handleMainSubmit(event) {
    const form = event.target.closest('form[data-form]')
    if (!form) return
    event.preventDefault()
    if (form.dataset.form === 'permission') submitPermission(form)
  }

  function handleMainChange(event) {
    if (!event.target.matches('[data-audit-filter]')) return
    auditState.filters[event.target.dataset.auditFilter] = event.target.value
    mainEl.innerHTML = auditHtml()
  }

  function modal(title, html) {
    document.querySelector('.sp-modal')?.remove()
    const element = document.createElement('div')
    element.className = 'sp-modal'
    element.innerHTML = `<div class="sp-modal-card" role="dialog" aria-modal="true" aria-label="${esc(title)}">
      <div class="sp-modal-head"><h3>${esc(title)}</h3><button type="button" class="sp-modal-close" aria-label="关闭">×</button></div>
      <div class="sp-modal-body">${html}</div>
    </div>`
    document.body.append(element)
    const close = () => element.remove()
    element.addEventListener('click', (event) => {
      if (event.target === element || event.target.closest('.sp-modal-close, .sp-dialog-cancel')) close()
    })
    return { element, close }
  }

  function openTeamModal(account = '') {
    const member = teamMembers.find((row) => row.account === account)
    if (account && !member) return
    const { element, close } = modal(member ? '编辑员工账号' : '创建员工账号', `
      <form class="sp-form" data-team-form>
        ${member ? `<p class="sp-form-wide">职工编码：${esc(member.staff_code)}</p>` : ''}
        <label>姓名<input name="name" required maxlength="40" value="${esc(member?.name || '')}" autocomplete="off"></label>
        <label>身份证号码<input name="account" required maxlength="18" pattern="[0-9]{17}[0-9Xx]" value="${esc(account)}" ${member ? 'readonly' : ''} autocomplete="off"></label>
        <label>岗位角色<select name="staff_role" aria-label="岗位角色" required>${ctx.roles.map((role) => `<option value="${esc(role.value)}" ${role.value === (member?.staff_role || 'doctor') ? 'selected' : ''}>${esc(role.label)}</option>`).join('')}</select></label>
        <label>科室<input name="department" required maxlength="60" value="${esc(member?.department || '')}" list="team-departments"><datalist id="team-departments">${['挂号收费室','药房','全科门诊室','内科','外科','五官科','检验室','体检中心','护理站','中医康复室','信息科'].map((name) => `<option value="${name}"></option>`).join('')}</datalist></label>
        <label>职称<input name="title" required maxlength="60" value="${esc(member?.title || '')}"></label>
        <label>${member ? '新密码（留空保留原密码）' : '初始密码'}<input name="password" type="password" ${member ? '' : 'required'} minlength="6" maxlength="72" autocomplete="new-password"></label>
        <p class="sp-form-wide sp-team-error" role="alert"></p>
        <div class="sp-form-wide sp-form-actions"><button type="button" class="sp-btn sp-dialog-cancel">取消</button><button type="submit" class="sp-btn sp-btn-primary">${member ? '保存修改' : '创建账号'}</button></div>
      </form>`)
    element.querySelector('form').addEventListener('submit', async (event) => {
      event.preventDefault()
      const form = event.target
      const submit = form.querySelector('[type="submit"]')
      if (submit.disabled) return
      submit.disabled = true
      const error = form.querySelector('[role="alert"]')
      error.textContent = ''
      try {
        const fields = Object.fromEntries(new FormData(form))
        const result = await api(member ? `/staff/team/${account}/update` : '/staff/team', fields)
        close()
        toast(`${member ? '已保存' : '已创建'} ${result.name} · ${result.staff_code}`)
        await refreshContext()
        await renderPanel(true)
      } catch (failure) { error.textContent = failure.message }
      finally { submit.disabled = false }
    })
    element.querySelector('input').focus()
  }

  function openTeamDelete(account) {
    const member = teamMembers.find((row) => row.account === account)
    if (!member) return
    const { element, close } = modal('删除员工账号', `<p>确定删除 ${esc(member.name)}（${esc(member.staff_code)}）的账号？删除后将立即退出登录，历史业务与职工编码保留归档。</p><p class="sp-team-error" role="alert"></p><div class="sp-form-actions"><button type="button" class="sp-btn sp-dialog-cancel">取消</button><button type="button" class="sp-btn sp-btn-primary" data-confirm-delete>确认删除</button></div>`)
    element.querySelector('[data-confirm-delete]').addEventListener('click', async (event) => {
      const button = event.currentTarget
      if (button.disabled) return
      button.disabled = true
      try {
        await api(`/staff/team/${account}/delete`, {})
        close()
        toast('账号已删除')
        await refreshContext()
        await renderPanel(true)
      } catch (failure) { element.querySelector('[role="alert"]').textContent = failure.message }
      finally { button.disabled = false }
    })
  }

  function openSupplierModal(drugId) {
    const drug = (window.__spDrugs || []).find((entry) => entry.id === drugId)
    if (!drug) return
    const supplier = supplierFor(drug)
    const dialog = modal('联系供应商', `<div class="sp-supplier">
      <div class="sp-supplier-icon">${svg('truck', 28)}</div>
      <h4>${esc(supplier.name)}</h4>
      <p>${esc(supplier.contact)} · ${esc(supplier.phone)}</p>
      <p class="sp-muted">药品：${esc(drug.name)}（${esc(drug.specification)}）<br/>当前库存 ${esc(drug.stock)} ${esc(drug.unit)}，预警线 ${esc(drug.threshold)} ${esc(drug.unit)}</p>
      ${has('purchase') ? '<button type="button" class="sp-btn sp-btn-primary" data-do-purchase>登记采购单</button>' : ''}
    </div>`)
    dialog.element.querySelector('[data-do-purchase]')?.addEventListener('click', () => {
      dialog.close()
      openPurchaseModal(drugId)
    })
  }

  async function openPurchaseModal(drugId, needed) {
    const drugs = window.__spDrugs || []
    const drug = drugs.find((entry) => entry.id === drugId) || drugs[0]
    if (!drug) return
    const supplier = supplierFor(drug)
    const quantity = needed || Math.max(Number(drug.threshold || 10) * 3 - Number(drug.stock || 0), 10)
    const dialog = modal('发起药品采购', `<form class="sp-form" data-modal-form="purchase">
      <label>药品<select name="drug_id">${drugs.map((entry) => `<option value="${esc(entry.id)}"${entry.id === drug.id ? ' selected' : ''}>${esc(entry.name)}</option>`).join('')}</select></label>
      <label>数量<input name="quantity" type="number" min="1" value="${quantity}" required /></label>
      <label>供应商<select name="supplier">${SUPPLIERS.map((entry) => `<option value="${esc(entry.name)}"${entry.name === supplier.name ? ' selected' : ''}>${esc(entry.name)}</option>`).join('')}</select></label>
      <label class="sp-form-wide">备注<input name="note" maxlength="300" placeholder="例如：库存为 0，联系供应商补货" /></label>
      <div class="sp-form-actions"><button type="button" class="sp-btn sp-btn-light" data-close>取消</button><button type="submit" class="sp-btn sp-btn-primary">提交采购单</button></div>
    </form>`)
    dialog.element.querySelector('[data-close]')?.addEventListener('click', dialog.close)
    dialog.element.querySelector('form').addEventListener('submit', async (event) => {
      event.preventDefault()
      const form = new FormData(event.target)
      try {
        await api('/staff/purchases', {
          drug_id: form.get('drug_id'),
          quantity: Number(form.get('quantity')),
          supplier: form.get('supplier'),
          note: form.get('note'),
        })
        dialog.close()
        toast('采购单已提交')
        await refreshContext()
        renderPanel(true)
      } catch (error) {
        toast(error.message, 'error')
      }
    })
  }

  async function openReceiveModal(purchaseId) {
    const drugs = window.__spDrugs || []
    const purchase = (window.__spPurchases || []).find((entry) => entry.id === purchaseId)
    if (!drugs.length) return
    const drug = purchase ? drugs.find((entry) => entry.id === purchase.drug_id) : drugs[0]
    const dialog = modal('药品入库', `<form class="sp-form" data-modal-form="receive">
      <label>药品<select name="drug_id"${purchase ? ' disabled' : ''}>${drugs.map((entry) => `<option value="${esc(entry.id)}"${entry.id === drug.id ? ' selected' : ''}>${esc(entry.name)}</option>`).join('')}</select></label>
      <label>批号<input name="batch" maxlength="40" value="B${new Date().getTime().toString().slice(-6)}" required /></label>
      <label>有效期<input name="expiry" type="date" value="${plusDays(365)}" required /></label>
      <label>数量<input name="quantity" type="number" min="1" value="${purchase?.quantity || 10}" required /></label>
      ${purchase ? `<input type="hidden" name="purchase_id" value="${esc(purchase.id)}" />` : ''}
      <div class="sp-form-actions"><button type="button" class="sp-btn sp-btn-light" data-close>取消</button><button type="submit" class="sp-btn sp-btn-primary">确认入库</button></div>
    </form>`)
    dialog.element.querySelector('[data-close]')?.addEventListener('click', dialog.close)
    const receiveRequestId = crypto.randomUUID()
    if (purchase) dialog.element.querySelector('[name="quantity"]').readOnly = true
    dialog.element.querySelector('form').addEventListener('submit', async (event) => {
      event.preventDefault()
      const form = new FormData(event.target)
      const drugId = purchase ? purchase.drug_id : form.get('drug_id')
      try {
        await api('/pharmacy-billing/stock', {
          request_id: receiveRequestId,
          drug_id: drugId,
          batch: form.get('batch'),
          expiry: form.get('expiry'),
          quantity: Number(form.get('quantity')),
          purchase_id: form.get('purchase_id') || undefined,
        })
        dialog.close()
        toast('入库完成')
        await refreshContext()
        renderPanel(true)
      } catch (error) {
        toast(error.message, 'error')
      }
    })
  }

  async function cancelPurchase(id) {
    try {
      await api(`/staff/purchases/${id}/cancel`, {})
      toast('采购单已取消')
      await refreshContext()
      renderPanel(true)
    } catch (error) {
      toast(error.message, 'error')
    }
  }

  function openDecisionModal(requestId, action) {
    const approve = action === 'approve'
    const dialog = modal(approve ? '通过权限申请' : '驳回权限申请', `<form class="sp-form" data-modal-form="decision">
      <label class="sp-form-wide">审批意见<textarea name="note" rows="3" maxlength="300" placeholder="可填写审批说明"></textarea></label>
      <div class="sp-form-actions"><button type="button" class="sp-btn sp-btn-light" data-close>取消</button><button type="submit" class="sp-btn ${approve ? 'sp-btn-primary' : 'sp-btn-danger'}">${approve ? '确认通过' : '确认驳回'}</button></div>
    </form>`)
    dialog.element.querySelector('[data-close]')?.addEventListener('click', dialog.close)
    dialog.element.querySelector('form').addEventListener('submit', async (event) => {
      event.preventDefault()
      const note = new FormData(event.target).get('note')
      try {
        await api(`/staff/permission-requests/${requestId}/decide`, { action: approve ? 'approve' : 'reject', note })
        dialog.close()
        toast(approve ? '已通过申请' : '已驳回申请')
        await refreshContext()
        renderPanel(true)
      } catch (error) {
        toast(error.message, 'error')
      }
    })
  }

  async function reviewAudit(id) {
    try {
      await api(`/staff/audit/${id}/review`, {})
      if (mainEl?.dataset.panel === 'audit') {
        auditState.rows = auditState.rows.map((row) => (String(row.id) === String(id) ? { ...row, reviewed: 1 } : row))
        mainEl.innerHTML = auditHtml()
      }
      toast('已标记复核')
    } catch (error) {
      toast(error.message, 'error')
    }
  }

  async function submitPermission(form) {
    const data = new FormData(form)
    try {
      await api('/staff/permission-requests', { permission: data.get('permission'), reason: data.get('reason') })
      toast('权限申请已提交')
      await refreshContext()
      renderPanel(true)
    } catch (error) {
      toast(error.message, 'error')
    }
  }

  async function refreshContext() {
    const requestedToken = sessionKey()
    try {
      const next = await api('/staff/context')
      if (requestedToken !== sessionKey() || !isStaffArea()) return
      const changed = JSON.stringify(ctx?.permissions) !== JSON.stringify(next.permissions)
      ctx = next
      contextToken = requestedToken
      ensureTopChip()
      renderSide(changed)
    } catch {
      // 保持当前页面
    }
  }

  async function boot() {
    if (booting || ctx || !isStaffArea() || !sessionKey()) return
    booting = true
    const requestedToken = sessionKey()
    try {
      const next = await api('/staff/context')
      if (requestedToken !== sessionKey() || !isStaffArea()) { booting = false; return }
      ctx = next
      contextToken = requestedToken
    } catch {
      booting = false
      return
    }
    if (!clickBound) {
      document.addEventListener('click', handleDocumentClick, true)
      window.addEventListener('clinic:route', () => {
        if (isStaffArea()) render()
        else if (ctx) cleanup()
      })
      clickBound = true
    }
    booting = false
    openGroup = defaultGroupFor()
    if (!ensureShell()) return
    renderSide(true)
    render(true)
    if (!pollTimer) {
      pollTimer = window.setInterval(() => {
        if (!isStaffArea() || !ctx || sessionKey() !== contextToken) {
          cleanup()
          return
        }
        if (!document.querySelector('.sp-side-inner')) {
          ensureShell()
        }
        render()
      }, 350)
    }
  }

  function cleanup() {
    window.clearInterval(pollTimer)
    pollTimer = null
    document.body.classList.remove('sp-active', 'sp-custom', 'sp-panel')
    document.querySelector('.sp-side-inner')?.remove()
    document.querySelector('.sp-main')?.remove()
    document.querySelector('.sp-top-role')?.remove()
    mainEl = null
    sideEl = null
    ctx = null
    contextToken = ''
    currentKey = ''
    renderSeq++
    document.querySelector('.sp-modal')?.remove()
  }

  function start() {
    window.addEventListener('clinic:snapshot', (event) => {
      if (!event.detail.data) {
        if (ctx) cleanup()
        return
      }
      if (event.detail.data.user.role !== 'staff' || event.detail.token !== contextToken || !ctx) return
      window.clearTimeout(refreshTimer)
      refreshTimer = window.setTimeout(async () => {
        if (contextRefreshing || !ctx) return
        contextRefreshing = true
        try {
          await refreshContext()
          if (!ctx || !isStaffArea()) return
          renderSide(true)
          // Keep a draft or an open confirmation intact while other roles work.
          if (path() === '/staff' && mainEl && !document.querySelector('.sp-modal') &&
              !mainEl.querySelector('form')?.contains(document.activeElement)) {
            const scrollY = window.scrollY
            await renderPanel(true)
            window.scrollTo(0, scrollY)
          }
          render()
        } finally { contextRefreshing = false }
      }, 250)
    })
    boot()
    window.setInterval(() => {
      if (!isStaffArea()) {
        if (ctx) cleanup()
        return
      }
      if (sessionKey() && !ctx) boot()
    }, 400)
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', start, { once: true })
  } else {
    start()
  }

  console.info('[staff-portal-v2]', VERSION)
})()
