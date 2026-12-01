import { api, signOut } from '../clinic'
import { clinicHref, localHref } from './paths'
import { sessionKey } from './session'

(() => {
  const assetRoot = clinicHref('/assets/')
  const VERSION = '2026-11-27-13'
  const ICONS = {
    home: '<path d="M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8"/><path d="M3 10a2 2 0 0 1 .709-1.528l7-5.999a2 2 0 0 1 2.582 0l7 5.999A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/>',
    calendar:
      '<path d="M8 2v4"/><path d="M16 2v4"/><rect width="18" height="18" x="3" y="4" rx="2"/><path d="M3 10h18"/><path d="M8 14h.01"/><path d="M12 14h.01"/><path d="M16 14h.01"/><path d="M8 18h.01"/><path d="M12 18h.01"/><path d="M16 18h.01"/>',
    syringe:
      '<path d="m18 2 4 4"/><path d="m17 7 3-3"/><path d="M19 9 8.7 19.3c-1 1-2.5 1-3.4 0l-.6-.6c-1-1-1-2.5 0-3.4L15 5"/><path d="m9 11 4 4"/><path d="m5 19-3 3"/><path d="m14 4 6 6"/>',
    message: '<path d="M7.9 20A9 9 0 1 0 4 16.1L2 22Z"/>',
    fileClock:
      '<path d="M16 22h2a2 2 0 0 0 2-2V7l-5-5H6a2 2 0 0 0-2 2v3"/><path d="M14 2v4a2 2 0 0 0 2 2h4"/><circle cx="8" cy="16" r="6"/><path d="M9.5 17.5 8 16.25V14"/>',
    clipboard:
      '<rect width="8" height="4" x="8" y="2" rx="1"/><path d="M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2"/><path d="M12 11h4"/><path d="M12 16h4"/><path d="M8 11h.01"/><path d="M8 16h.01"/>',
    heart:
      '<path d="M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z"/><path d="M3.22 12H9.5l.5-1 2 4.5 2-7 1.5 3.5h5.27"/>',
    wallet:
      '<path d="M19 7V4a1 1 0 0 0-1-1H5a2 2 0 0 0 0 4h15a1 1 0 0 1 1 1v4h-3a2 2 0 0 0 0 4h3a1 1 0 0 0 1-1v-2a1 1 0 0 0-1-1"/><path d="M3 5v14a2 2 0 0 0 2 2h15a1 1 0 0 0 1-1v-4"/>',
    users:
      '<path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/>',
    bell: '<path d="M10.268 21a2 2 0 0 0 3.464 0"/><path d="M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326"/>',
    logout:
      '<path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><polyline points="16 17 21 12 16 7"/><line x1="21" x2="9" y1="12" y2="12"/>',
    phone:
      '<path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72c.127.96.361 1.903.7 2.81a2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45c.907.339 1.85.573 2.81.7A2 2 0 0 1 22 16.92z"/>',
    leaf: '<path d="M11 20A7 7 0 0 1 9.8 6.1C15.5 5 17 4.48 19 2c1 2 2 4.18 2 8 0 5.5-4.78 10-10 10Z"/><path d="M2 21c0-3 1.85-5.36 5.08-6C9.5 14.52 12 13 13 12"/>',
    chevron: '<path d="m9 18 6-6-6-6"/>',
    info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v5"/><path d="M12 8h.01"/>',
    menu: '<line x1="4" x2="20" y1="12" y2="12"/><line x1="4" x2="20" y1="6" y2="6"/><line x1="4" x2="20" y1="18" y2="18"/>',
  }
  const BRAND_ICON =
    `<img src="${assetRoot}seal-Dlpkz0CR.webp" alt="北京科技大学校徽" />`
  const FALLBACK_AVATAR =
    'data:image/svg+xml;charset=utf-8,' +
    encodeURIComponent(
      '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 96 96"><rect width="96" height="96" rx="48" fill="#dff3ec"/><circle cx="48" cy="37" r="17" fill="#8a5a44"/><path d="M20 88c2-20 14-28 28-28s26 8 28 28" fill="#3f8f7a"/><circle cx="42" cy="36" r="2" fill="#2b1b14"/><circle cx="54" cy="36" r="2" fill="#2b1b14"/><path d="M43 44c3 3 7 3 10 0" stroke="#2b1b14" stroke-width="2" fill="none" stroke-linecap="round"/></svg>',
    )
  const BILL_STATUS = {
    paid: { label: '已支付', cls: 'is-paid' },
    pending: { label: '待支付', cls: 'is-pending' },
    refunded: { label: '已退款', cls: 'is-refunded' },
  }
  const PAGE_BANNERS = {
    '/student/booking': { img: 'ustb-hongboyuan.jpg', title: '预约挂号', desc: '选择科室和时段，预约校医院号源' },
    '/student/visits': { img: 'ustb-stadium.jpg', title: '就诊记录', desc: '查看门诊记录、诊断和处方信息' },
    '/student/reports': { img: 'ustb-gym-close.jpg', title: '检查报告', desc: '查看检验检查结果和医生建议' },
    '/student/profile': { img: 'ustb-main-building.jpg', title: '健康档案', desc: '管理个人健康信息和体检数据' },
    '/student/billing': { img: 'ustb-hongboyuan.jpg', title: '缴费中心', desc: '查看待缴费账单和历史缴费记录' },
    '/student/receipts': { img: 'ustb-hongboyuan.jpg', title: '缴费中心', desc: '查看待缴费账单和历史缴费记录' },
    '/student/account': { img: 'ustb-gym-close.jpg', title: '个人设置', desc: '管理账号、密码和个人资料' },
  }

  let root = null
  let pollTimer = null
  let cachedData = null
  let cachedAvatar = FALLBACK_AVATAR
  let cachedToken = null
  let dataDirty = false

  function applySharedSnapshot(event) {
    const { data, token } = event.detail
    if (!data || data.user.role !== 'student') {
      cachedData = null
      cachedToken = null
      check()
      return
    }
    if (token !== sessionKey()) return
    const changed = JSON.stringify(data) !== JSON.stringify(cachedData)
    cachedData = data
    cachedToken = token
    if (changed && root && isHome()) dataDirty = true
    requestAnimationFrame(check)
  }

  const esc = (value) =>
    String(value ?? '').replace(
      /[&<>"']/g,
      (char) =>
        ({
          '&': '&amp;',
          '<': '&lt;',
          '>': '&gt;',
          '"': '&quot;',
          "'": '&#39;',
        })[char],
    )

  const svg = (name, size = 20, stroke = 2) =>
    `<svg viewBox="0 0 24 24" width="${size}" height="${size}" fill="none" stroke="currentColor" stroke-width="${stroke}" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${ICONS[name] || ''}</svg>`

  const money = (cents) => (Number(cents || 0) / 100).toFixed(2)

  const pad = (value) => String(value).padStart(2, '0')
  const parseDay = (value) => {
    const [year, month, date] = String(value || '').split('-').map(Number)
    return new Date(year || 2000, (month || 1) - 1, date || 1)
  }
  const dayOffset = (value, offset) => {
    const date = parseDay(value)
    date.setDate(date.getDate() + offset)
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
  }
  const relativeDay = (value, base) => {
    const diff = Math.round((parseDay(value) - parseDay(base)) / 86_400_000)
    if (diff === 0) return '今日'
    if (diff === 1) return '明日'
    const date = parseDay(value)
    return `${date.getMonth() + 1}月${date.getDate()}日`
  }
  const greeting = () => {
    const hour = new Date().getHours()
    if (hour < 6) return '夜深了'
    if (hour < 11) return '早上好'
    if (hour < 13) return '中午好'
    if (hour < 18) return '下午好'
    return '晚上好'
  }

  const isHome = () => {
    const path = localHref(location.pathname).replace(/\/+$/, '') || '/'
    return path === '/student'
  }

  const studentPath = () => localHref(location.pathname).replace(/\/+$/, '') || '/'
  const isStudentArea = () => isHome() || studentPath().startsWith('/student/')
  const currentPanel = () => new URLSearchParams(location.search).get('panel') || ''
  const currentUrl = () => `${studentPath()}${location.search}`

  const HELP_HTML = `<button type="button" class="shm-help" data-help>
    <div>
      <strong>需要帮助？</strong>
      <small>联系校医院值班室</small>
    </div>
    <span class="shm-help-icon">${svg('phone', 19)}</span>
  </button>`

  function navHtml(path) {
    const activePath = path === '/student/receipts' ? '/student/billing' : path
    const panel = currentPanel()
    const link = (href, icon, label) => {
      const [hrefPath, query] = href.split('?')
      const active = query
        ? hrefPath === activePath && location.search === `?${query}`
        : hrefPath === activePath && !panel
      return `<a href="${clinicHref(href)}" class="${active ? 'is-active' : ''}">${svg(icon, 20)}<span>${label}</span><span class="shm-chevron">${svg('chevron', 16)}</span></a>`
    }

    return [
      link('/student', 'home', '首页'),
      '<p class="shm-caption">就诊服务</p>',
      link('/student/booking', 'calendar', '预约挂号'),
      link('/student?panel=exam', 'heart', '体检服务'),
      link('/student?panel=vaccine', 'syringe', '疫苗接种'),
      link('/student/visits', 'fileClock', '就诊记录'),
      '<p class="shm-caption">个人中心</p>',
      link('/student/reports', 'clipboard', '检查报告'),
      link('/student/profile', 'heart', '健康档案'),
      link('/student/billing', 'wallet', '缴费中心'),
      link('/student/account', 'users', '个人设置'),
    ].join('')
  }

  function ensureSubpageHero() {
    const main = document.querySelector('.portal-main')
    const hero = main?.querySelector('.portal-hero')
    if (!hero) return
    const path = studentPath()
    const info = PAGE_BANNERS[path] || PAGE_BANNERS['/student/booking']
    if (hero.dataset.ustbPath === path) return
    hero.dataset.ustbPath = path
    hero.classList.add('shm-ustb-hero')
    hero.style.backgroundImage = `linear-gradient(100deg, rgba(4, 33, 55, 0.9), rgba(4, 33, 55, 0.3)), url('${assetRoot}${info.img}')`
  }

  function closeMobileNav() {
    if (root) {
      root.querySelector('.shm-side')?.classList.remove('is-open')
      const backdrop = root.querySelector('.shm-backdrop')
      if (backdrop) backdrop.hidden = true
    }
    const toggle = document.querySelector('.nav-toggle')
    if (toggle?.getAttribute('aria-expanded') === 'true') toggle.click()
    const overlay = document.querySelector('.portal-overlay')
    if (overlay && getComputedStyle(overlay).display !== 'none') overlay.click()
  }

  function spaNavigate(href) {
    closeMobileNav()
    if (currentUrl() === href) {
      window.scrollTo({ top: 0, behavior: 'smooth' })
      return
    }
    window.dispatchEvent(new CustomEvent('clinic:navigate', { detail: { path: href } }))
  }

  function handleLinkClick(event) {
    if (
      event.defaultPrevented ||
      event.button !== 0 ||
      event.metaKey ||
      event.ctrlKey ||
      event.shiftKey ||
      event.altKey
    ) {
      return
    }

    const element = event.target instanceof Element ? event.target : null
    const link = element?.closest('a[href]')
    if (!link) return
    if (!link.closest('.shm-root') && !link.closest('.shm-side-embedded')) return
    if (link.target === '_blank' || link.hasAttribute('download')) return

    const href = localHref(link.getAttribute('href') || '')
    if (href?.startsWith('#') && link.classList.contains('shm-exam-stat')) {
      event.preventDefault()
      document.getElementById(href.slice(1))?.scrollIntoView({ behavior: 'smooth', block: 'start' })
      return
    }
    if (!href || !href.startsWith('/student')) return

    event.preventDefault()
    spaNavigate(href)
  }

  function buildPage(data, avatar) {
    if (currentPanel() === 'exam') return buildExamPage(data, avatar)
    if (currentPanel() === 'vaccine') return buildVaccinePage(data, avatar)
    const bills = [...(data.bills || [])].sort(
      (a, b) =>
        String(b.day || '').localeCompare(String(a.day || '')) ||
        String(a.id || '').localeCompare(String(b.id || '')),
    )
    const latestBills = bills.slice(0, 3)
    const pendingBills = bills.filter((bill) => bill.status === 'pending')
    const pendingAmount = pendingBills.reduce((sum, bill) => sum + Number(bill.amount || 0), 0)
    const reports = data.reports || []
    const reportReady = reports.some((report) => report.result)
    const today = data.day || new Date().toISOString().slice(0, 10)
    const nextSchedule = (data.schedule || [])
      .filter(
        (schedule) =>
          !schedule.closed &&
          String(schedule.day || '') >= today &&
          Number(schedule.booked || 0) + Number(schedule.frozen || 0) <
            Number(schedule.capacity || 0),
      )
      .sort((a, b) => String(a.day).localeCompare(String(b.day)))[0]
    const upcoming = (data.visits || [])
      .filter(
        (visit) =>
          ['active', 'waiting', 'booked'].includes(visit.status) &&
          String(visit.day || '') >= today,
      )
      .sort((a, b) => String(a.day).localeCompare(String(b.day)))[0]
    const appointmentLabel = upcoming
      ? `${relativeDay(upcoming.day, today)} ${upcoming.shift === '下午' ? '14:00' : '09:00'} ${upcoming.department}预约`
      : nextSchedule
        ? `${relativeDay(nextSchedule.day, today)} ${nextSchedule.shift === '下午' ? '14:00' : '09:00'} ${nextSchedule.department}可约`
        : '暂无预约'
    const appointmentHref = upcoming ? '/student/visits' : '/student/booking'
    const pendingLabel = pendingAmount > 0 ? `待缴费 ${money(pendingAmount)} 元` : '暂无待缴费'
    const noticeList = (data.notices || []).slice(0, 3)
    const noticeDate = dayOffset(today, -1)
    const noticeHtml = noticeList.length
      ? noticeList
          .map(
            (notice, index) => `
            <li class="shm-notice" data-notice="${index}" role="button" tabindex="0">
              <span class="shm-alert${index === 2 ? ' is-warn' : ''}">!</span>
              <span class="shm-notice-title">${index < 2 ? '【紧急】' : ''}${esc(notice.title)}</span>
              <span class="shm-notice-date">${noticeDate}</span>
              <span class="shm-chevron">${svg('chevron', 16)}</span>
            </li>`,
          )
          .join('')
      : '<li class="shm-empty">暂无公告</li>'

    const billHtml = latestBills.length
      ? latestBills
          .map((bill) => {
            const status = BILL_STATUS[bill.status] || {
              label: bill.status || '未知',
              cls: 'is-other',
            }
            return `
              <li class="shm-bill">
                <span class="shm-bill-main"><span class="shm-bill-date">${esc(bill.day)}</span>${esc(bill.department)} · ${esc(bill.item)}</span>
                <span class="shm-bill-amount">${money(bill.amount)} 元</span>
                <span class="shm-pill ${status.cls}">${status.label}</span>
              </li>`
          })
          .join('')
      : '<li class="shm-empty">暂无账单记录</li>'

    const quickItems = [
      ['/student/booking', 'calendar', '预约挂号', 'is-green'],
      ['/student?panel=exam', 'heart', '体检服务', 'is-green'],
      ['/student/reports', 'clipboard', '检查报告', ''],
      ['/student/billing', 'wallet', '缴费中心', ''],
      ['/student?panel=vaccine', 'leaf', '疫苗接种', 'is-green'],
    ]
    const quickHtml = quickItems
      .map(
        ([href, icon, label, tone]) => `
          <a href="${clinicHref(href)}">
            <span class="shm-qicon ${tone}">${svg(icon, 32, 1.8)}</span>
            <span>${label}</span>
          </a>`,
      )
      .join('')

    return `
      <div class="shm-app">
        <header class="shm-top">
          <button class="shm-menu" type="button" aria-label="打开导航">${svg('menu', 22)}</button>
          <a class="shm-brand" href="${clinicHref('/student')}">
            <span class="shm-brand-icon">${BRAND_ICON}</span>
            <span>北京科技大学校医院</span>
          </a>
          <div class="shm-top-actions">
            <a class="shm-user" href="${clinicHref('/student/account')}" aria-label="个人中心">
              <img src="${esc(avatar)}" alt="" />
              <span>
                <strong>${esc(data.user?.name || '用户')}</strong>
                <small>${esc(data.patient?.campus_id || data.user?.account || '')}</small>
              </span>
            </a>
            <button class="shm-iconbtn shm-bell" type="button" aria-label="消息通知">
              ${svg('bell', 21)}
              <i class="shm-dot"></i>
            </button>
            <button class="shm-logout" type="button">
              ${svg('logout', 18)}
              <span>退出登录</span>
            </button>
          </div>
        </header>

        <aside class="shm-side">
          <nav class="shm-nav" aria-label="主导航">${navHtml('/student')}</nav>
          ${HELP_HTML}
        </aside>
        <button class="shm-backdrop" type="button" aria-label="关闭导航" hidden></button>

        <main class="shm-main">
          <section class="shm-hero">
            <span class="shm-campus-tag">北京科技大学 · 校医院</span>
            <div class="shm-greeting"><h1>${greeting()}，${esc(data.user?.name || '用户')}</h1></div>
            <div class="shm-status">
              <a href="${clinicHref('/student/reports')}">
                ${svg('clipboard', 22)}
                <span>${reportReady ? '检验报告已出' : '暂无新报告'}</span>
              </a>
              <a href="${clinicHref(appointmentHref)}">
                ${svg('calendar', 22)}
                <span>${appointmentLabel}</span>
              </a>
              <a href="${clinicHref('/student/billing')}">
                ${svg('wallet', 22)}
                <span>${pendingLabel}</span>
              </a>
            </div>
            <img class="shm-building" src="${assetRoot}clinic-DuBnsdEE.webp" alt="" />
          </section>

          <nav class="shm-quick" aria-label="快捷服务">${quickHtml}</nav>

          <section class="shm-campus-gallery" aria-label="北京科技大学校园风光">
            <div class="shm-campus-gallery-head">
              <span>北科大 · 校园健康</span>
              <small>求实鼎新，守护每一位患者</small>
            </div>
            <div class="shm-campus-gallery-grid">
              <figure><img src="${assetRoot}ustb-hongboyuan.jpg" alt="" loading="lazy" /><figcaption>鸿博园</figcaption></figure>
              <figure><img src="${assetRoot}ustb-stadium.jpg" alt="" loading="lazy" /><figcaption>体育场 · 追求卓越</figcaption></figure>
              <figure><img src="${assetRoot}ustb-gym-close.jpg" alt="" loading="lazy" /><figcaption>体育馆</figcaption></figure>
            </div>
          </section>

          <div class="shm-grid">
            <section class="shm-card shm-bills">
              <div class="shm-card-head">
                <h2>我的账单</h2>
                <a class="shm-more" href="${clinicHref('/student/billing')}">全部账单 ${svg('chevron', 15)}</a>
              </div>
              <ul>${billHtml}</ul>
            </section>

            <section class="shm-card shm-notices">
              <div class="shm-card-head"><h2>校医院公告</h2></div>
              <ul>${noticeHtml}</ul>
            </section>
          </div>

          <a class="shm-tip" href="${clinicHref('/student/profile')}">
            <span class="shm-info">${svg('info', 20)}</span>
            <span>防疫提示　勤洗手、戴口罩，如有发热请及时到校医院就诊</span>
            <span class="shm-chevron">${svg('chevron', 18)}</span>
          </a>
        </main>
      </div>

      <div class="shm-modal" hidden>
        <div class="shm-modal-card" role="dialog" aria-modal="true" aria-labelledby="shm-modal-title">
          <div class="shm-modal-head">
            <h3 id="shm-modal-title"></h3>
            <button class="shm-modal-x" type="button" aria-label="关闭">×</button>
          </div>
          <p class="shm-modal-text"></p>
          <button class="shm-modal-ok" type="button">知道了</button>
        </div>
      </div>`
  }

  function buildExamPage(data, avatar) {
    const exams = [...(data.exams || [])].sort(
      (a, b) => String(b.day || '').localeCompare(String(a.day || '')),
    )
    const completed = exams.filter((exam) => Number(exam.completed) === 1)
    const pending = exams.filter((exam) => Number(exam.completed) !== 1)
    const today = data.day || new Date().toISOString().slice(0, 10)
    const latestDone = completed[0]?.day || '暂无'
    let defaultDay = dayOffset(today, 1)
    for (let offset = 1; offset <= 60; offset += 1) {
      const candidate = dayOffset(today, offset)
      if (!exams.some((exam) => exam.day === candidate)) {
        defaultDay = candidate
        break
      }
    }
    const packages = ['入学体检', '常规体检', '毕业生体检', '入职体检']
    const examItems =
      Array.isArray(data.examItems) && data.examItems.length
        ? data.examItems
        : [
            { id: 'general', label: '一般检查（身高、体重、血压）' },
            { id: 'vision', label: '视力' },
            { id: 'blood', label: '血常规' },
            { id: 'liver', label: '肝功能' },
            { id: 'ecg', label: '心电图' },
            { id: 'urine', label: '尿常规' },
            { id: 'chest', label: '胸部 X 光' },
          ]
    const itemLabel = (id) => examItems.find((item) => item.id === id)?.label || ''
    const defaultItems = new Set(
      ['general', 'vision', 'blood'].filter((id) => examItems.some((item) => item.id === id)),
    )
    const valueFields = [
      ['height', '身高', 'cm'],
      ['weight', '体重', 'kg'],
      ['pressure', '血压', 'mmHg'],
      ['vision', '视力', ''],
      ['blood_test', '血常规', ''],
    ]
    const recordCard = (exam) => {
      const details = exam.details && typeof exam.details === 'object' ? exam.details : {}
      const done = Number(exam.completed) === 1
      const values = valueFields
        .filter(([key]) => details[key])
        .map(
          ([key, label, unit]) =>
            `<div><dt>${label}</dt><dd>${esc(details[key])}${unit ? ` ${unit}` : ''}</dd></div>`,
        )
        .join('')
      const selectedItems = (Array.isArray(details.items) ? details.items : [])
        .map(itemLabel)
        .filter(Boolean)
      return `<article class="shm-exam-record">
        <div class="shm-exam-record-head">
          <div><strong>${esc(exam.day)}</strong><span>${esc(details.package || '健康体检')}</span></div>
          <span class="shm-pill ${done ? 'is-paid' : 'is-pending'}">${done ? '已体检' : '待体检'}</span>
        </div>
        ${
          selectedItems.length
            ? `<div class="shm-exam-chips">${selectedItems.map((label) => `<span>${esc(label)}</span>`).join('')}</div>`
            : ''
        }
        ${
          done
            ? values
              ? `<dl class="shm-exam-values">${values}</dl>`
              : ''
            : `<p class="shm-exam-pending">预约已登记，请于当天到校医院体检中心报到。${details.note ? ` 备注：${esc(details.note)}` : ''}</p>`
        }
        ${done && exam.conclusion ? `<div class="shm-exam-conclusion"><strong>体检结论</strong><p>${esc(exam.conclusion)}</p></div>` : ''}
        ${done && exam.advice ? `<div class="shm-exam-conclusion"><strong>医生建议</strong><p>${esc(exam.advice)}</p></div>` : ''}
        ${done && details.note ? `<p class="shm-exam-note">备注：${esc(details.note)}</p>` : ''}
      </article>`
    }
    const pendingHtml = pending.length
      ? pending.map(recordCard).join('')
      : '<div class="shm-empty">暂无待体检的预约。</div>'
    const completedHtml = completed.length
      ? completed.map(recordCard).join('')
      : '<div class="shm-empty">暂无已体检的记录。</div>'
    const itemHtml = examItems
      .map(
        (item) => `<label class="shm-exam-item">
          <input type="checkbox" name="items" value="${esc(item.id)}"${defaultItems.has(item.id) ? ' checked' : ''} />
          <span>${esc(item.label)}</span>
        </label>`,
      )
      .join('')

    return `<div class="shm-app">
      <header class="shm-top">
        <button class="shm-menu" type="button" aria-label="打开导航">${svg('menu', 22)}</button>
        <a class="shm-brand" href="${clinicHref('/student')}">
          <span class="shm-brand-icon">${BRAND_ICON}</span>
          <span>北京科技大学校医院</span>
        </a>
        <div class="shm-top-actions">
          <a class="shm-user" href="${clinicHref('/student/account')}" aria-label="个人中心">
            <img src="${esc(avatar)}" alt="" />
            <span>
              <strong>${esc(data.user?.name || '用户')}</strong>
              <small>${esc(data.patient?.campus_id || data.user?.account || '')}</small>
            </span>
          </a>
          <button class="shm-iconbtn shm-bell" type="button" aria-label="消息通知">
            ${svg('bell', 21)}
            <i class="shm-dot"></i>
          </button>
          <button class="shm-logout" type="button">
            ${svg('logout', 18)}
            <span>退出登录</span>
          </button>
        </div>
      </header>

      <aside class="shm-side">
        <nav class="shm-nav" aria-label="主导航">${navHtml('/student')}</nav>
        ${HELP_HTML}
      </aside>
      <button class="shm-backdrop" type="button" aria-label="关闭导航" hidden></button>

      <main class="shm-main shm-exam-main">
        <section class="shm-exam-head">
          <div>
            <span class="shm-eyebrow">北京科技大学 · 健康管理</span>
            <h1>体检服务</h1>
            <p>预约体检，自选检查项目，查看体检结果和医生建议</p>
          </div>
          <a class="shm-exam-link" href="${clinicHref('/student/profile')}">健康档案 ${svg('chevron', 16)}</a>
        </section>

        <section class="shm-exam-stats">
          <a class="shm-exam-stat" href="#shm-exam-pending">
            <span>待体检</span>
            <strong>${pending.length}</strong>
            <small>点击查看待体检</small>
          </a>
          <a class="shm-exam-stat" href="#shm-exam-completed">
            <span>已体检</span>
            <strong>${completed.length}</strong>
            <small>点击查看体检记录</small>
          </a>
          <article class="shm-exam-stat">
            <span>最近一次</span>
            <strong class="is-date">${esc(latestDone)}</strong>
            <small>最近完成的体检</small>
          </article>
        </section>

        <div class="shm-exam-grid">
          <section class="shm-card shm-exam-book">
            <div class="shm-card-head"><h2>预约体检</h2><span>最多提前 60 天</span></div>
            <form class="shm-exam-form" data-exam-form>
              <label>体检日期
                <input type="date" name="day" value="${defaultDay}" min="${today}" max="${dayOffset(today, 60)}" required />
              </label>
              <label>体检类型
                <select name="package">${packages.map((name) => `<option value="${name}">${name}</option>`).join('')}</select>
              </label>
              <fieldset class="shm-exam-items">
                <legend>选择体检项目 <small>至少选一项</small></legend>
                <div class="shm-exam-item-grid">${itemHtml}</div>
              </fieldset>
              <label>备注（可选）
                <input name="note" maxlength="200" placeholder="如需要空腹、既往病史等" />
              </label>
              <button class="shm-exam-submit" type="submit">提交预约</button>
            </form>
          </section>

          <section class="shm-card shm-exam-tips">
            <div class="shm-card-head"><h2>体检须知</h2></div>
            <ul>
              <li>体检前一天清淡饮食，晚上 10 点后禁食。</li>
              <li>请携带校园卡，按预约日期到校医院体检中心报到。</li>
              <li>如有晕血、过敏史或特殊情况，请提前告知医护人员。</li>
              <li>体检完成后，结果会在本页和健康档案中同步。</li>
            </ul>
          </section>
        </div>

        <section class="shm-card shm-exam-section" id="shm-exam-pending">
          <div class="shm-card-head"><h2>待体检</h2><span>${pending.length} 次</span></div>
          <div class="shm-exam-list">${pendingHtml}</div>
        </section>

        <section class="shm-card shm-exam-section" id="shm-exam-completed">
          <div class="shm-card-head"><h2>已体检</h2><span>${completed.length} 次</span></div>
          <div class="shm-exam-list">${completedHtml}</div>
        </section>
      </main>
    </div>

    <div class="shm-modal" hidden>
      <div class="shm-modal-card" role="dialog" aria-modal="true" aria-labelledby="shm-modal-title">
        <div class="shm-modal-head">
          <h3 id="shm-modal-title"></h3>
          <button class="shm-modal-x" type="button" aria-label="关闭">×</button>
        </div>
        <p class="shm-modal-text"></p>
        <button class="shm-modal-ok" type="button">知道了</button>
      </div>
    </div>`
  }
  function buildVaccinePage(data, avatar) {
    const today = data.day || new Date().toISOString().slice(0, 10)
    const options = data.vaccines || []
    const records = (data.vaccinations || []).map((row) => ({
      ...row,
      completed: row.completed === true,
    }))
    const upcoming = records.filter((row) => !row.completed)
    const completed = records.filter((row) => row.completed)
    const availableCount = options.filter(
      (option) =>
        Number(option.remaining || 0) > 0 &&
        !upcoming.some((row) => row.vaccine_id === option.id) &&
        !completed.some((row) => row.vaccine_id === option.id),
    ).length
    const booked = new Set(records.map((row) => row.vaccine_id))
    const optionHtml = options
      .map((option) => {
        const bookedHere = upcoming.some((row) => row.vaccine_id === option.id)
        const received = completed.some((row) => row.vaccine_id === option.id)
        const remaining = Number(option.remaining || 0)
        const full = remaining <= 0
        let action = ''
        if (received) action = '<span class="shm-vaccine-state is-done">已接种</span>'
        else if (bookedHere) action = '<span class="shm-vaccine-state is-booked">已预约</span>'
        else if (full) action = '<span class="shm-vaccine-state is-full">已约满</span>'
        else
          action = `<button type="button" class="shm-vaccine-book" data-vaccine-book="${esc(option.id)}" data-vaccine-name="${esc(option.name)}" data-vaccine-day="${esc(option.day)}">立即预约</button>`
        return `<article class="shm-vaccine-card">
          <div class="shm-vaccine-card-head">
            <span class="shm-vaccine-icon">${svg('syringe', 22)}</span>
            <div><h3>${esc(option.name)}</h3><small>${esc(option.audience || '')}</small></div>
            <span class="shm-vaccine-remain${full ? ' is-full' : ''}">剩余 ${remaining} 个名额</span>
          </div>
          <dl class="shm-vaccine-meta">
            <div><dt>接种日期</dt><dd>${esc(option.day)}</dd></div>
            <div><dt>接种地点</dt><dd>${esc(option.location || '校医院预防接种门诊')}</dd></div>
          </dl>
          <div class="shm-vaccine-action">${action}</div>
        </article>`
      })
      .join('')
    const upcomingHtml = upcoming.length
      ? upcoming
          .map(
            (row) => `<article class="shm-vaccine-record">
              <div class="shm-vaccine-record-head">
                <div><strong>${esc(row.name || row.vaccine_id)}</strong><span>${esc(row.day)} · ${esc(row.location || '校医院预防接种门诊')}</span></div>
                <span class="shm-pill is-pending">待接种</span>
              </div>
              <button type="button" class="shm-vaccine-cancel" data-vaccine-cancel="${esc(row.vaccine_id)}" data-vaccine-name="${esc(row.name || row.vaccine_id)}">取消预约</button>
            </article>`,
          )
          .join('')
      : '<div class="shm-empty">还没有待接种的预约。</div>'
    const completedHtml = completed.length
      ? completed
          .map(
            (row) => `<article class="shm-vaccine-record is-done">
              <div class="shm-vaccine-record-head">
                <div><strong>${esc(row.name || row.vaccine_id)}</strong><span>${esc(row.day)} · ${esc(row.location || '校医院预防接种门诊')}</span></div>
                <span class="shm-pill is-paid">已接种</span>
              </div>
            </article>`,
          )
          .join('')
      : '<div class="shm-empty">还没有已接种的记录。</div>'

    return `<div class="shm-app">
      <header class="shm-top">
        <button class="shm-menu" type="button" aria-label="打开导航">${svg('menu', 22)}</button>
        <a class="shm-brand" href="${clinicHref('/student')}">
          <span class="shm-brand-icon">${BRAND_ICON}</span>
          <span>北京科技大学校医院</span>
        </a>
        <div class="shm-top-actions">
          <a class="shm-user" href="${clinicHref('/student/account')}" aria-label="个人中心">
            <img src="${esc(avatar)}" alt="" />
            <span>
              <strong>${esc(data.user?.name || '用户')}</strong>
              <small>${esc(data.patient?.campus_id || data.user?.account || '')}</small>
            </span>
          </a>
          <button class="shm-iconbtn shm-bell" type="button" aria-label="消息通知">
            ${svg('bell', 21)}
            <i class="shm-dot"></i>
          </button>
          <button class="shm-logout" type="button">
            ${svg('logout', 18)}
            <span>退出登录</span>
          </button>
        </div>
      </header>

      <aside class="shm-side">
        <nav class="shm-nav" aria-label="主导航">${navHtml('/student')}</nav>
        ${HELP_HTML}
      </aside>
      <button class="shm-backdrop" type="button" aria-label="关闭导航" hidden></button>

      <main class="shm-main shm-vaccine-main">
        <section class="shm-exam-head">
          <div>
            <span class="shm-eyebrow">北京科技大学 · 预防接种</span>
            <h1>疫苗接种</h1>
            <p>查看疫苗名额，预约接种并查看已完成的接种记录</p>
          </div>
          <a class="shm-exam-link" href="${clinicHref('/student/profile')}">健康档案 ${svg('chevron', 16)}</a>
        </section>

        <section class="shm-exam-stats">
          <article class="shm-exam-stat">
            <span>可预约疫苗</span>
            <strong>${availableCount}</strong>
            <small>当前可预约种类</small>
          </article>
          <a class="shm-exam-stat" href="#shm-vaccine-upcoming">
            <span>待接种</span>
            <strong>${upcoming.length}</strong>
            <small>点击查看预约</small>
          </a>
          <a class="shm-exam-stat" href="#shm-vaccine-records">
            <span>已接种</span>
            <strong>${completed.length}</strong>
            <small>点击查看记录</small>
          </a>
        </section>

        <section class="shm-card shm-vaccine-options">
          <div class="shm-card-head"><h2>可预约疫苗</h2><span>剩余名额实时更新</span></div>
          <div class="shm-vaccine-grid">${optionHtml || '<div class="shm-empty">暂无可预约疫苗。</div>'}</div>
        </section>

        <section class="shm-card shm-vaccine-section" id="shm-vaccine-upcoming">
          <div class="shm-card-head"><h2>我的预约</h2><span>${upcoming.length} 条待接种</span></div>
          <div class="shm-vaccine-list">${upcomingHtml}</div>
        </section>

        <section class="shm-card shm-vaccine-section" id="shm-vaccine-records">
          <div class="shm-card-head"><h2>我的接种记录</h2><span>${completed.length} 条已接种</span></div>
          <div class="shm-vaccine-list">${completedHtml}</div>
        </section>
      </main>
    </div>

    <div class="shm-modal" hidden>
      <div class="shm-modal-card" role="dialog" aria-modal="true" aria-labelledby="shm-modal-title">
        <div class="shm-modal-head">
          <h3 id="shm-modal-title"></h3>
          <button class="shm-modal-x" type="button" aria-label="关闭">×</button>
        </div>
        <p class="shm-modal-text"></p>
        <button class="shm-modal-ok" type="button">知道了</button>
      </div>
    </div>`
  }

  function showMessage(title, text) {
    if (root) {
      const modal = root.querySelector('.shm-modal')
      const titleEl = root.querySelector('#shm-modal-title')
      const textEl = root.querySelector('.shm-modal-text')
      if (modal && titleEl && textEl) {
        titleEl.textContent = title
        textEl.textContent = text
        modal.hidden = false
        return
      }
    }

    const modal = document.createElement('div')
    modal.className = 'shm-modal'
    modal.innerHTML = `<div class="shm-modal-card" role="dialog" aria-modal="true" aria-labelledby="shm-modal-title">
      <div class="shm-modal-head">
        <h3 id="shm-modal-title"></h3>
        <button class="shm-modal-x" type="button" aria-label="关闭">×</button>
      </div>
      <p class="shm-modal-text"></p>
      <button class="shm-modal-ok" type="button">知道了</button>
    </div>`
    modal.querySelector('#shm-modal-title').textContent = title
    modal.querySelector('.shm-modal-text').textContent = text
    document.body.append(modal)
    const close = () => modal.remove()
    modal.addEventListener('click', (event) => {
      if (
        event.target === modal ||
        event.target.closest('.shm-modal-x') ||
        event.target.closest('.shm-modal-ok')
      ) {
        close()
      }
    })
  }

  function bind(data) {
    const modal = root.querySelector('.shm-modal')
    const side = root.querySelector('.shm-side')
    const backdrop = root.querySelector('.shm-backdrop')
    const closeMenu = () => {
      side.classList.remove('is-open')
      backdrop.hidden = true
    }

    root.querySelector('.shm-menu')?.addEventListener('click', () => {
      const open = side.classList.toggle('is-open')
      backdrop.hidden = !open
    })
    backdrop?.addEventListener('click', closeMenu)
    root.querySelectorAll('.shm-side a').forEach((link) => link.addEventListener('click', closeMenu))

    const closeModal = () => {
      modal.hidden = true
    }

    modal.addEventListener('click', (event) => {
      if (
        event.target === modal ||
        event.target.closest('.shm-modal-x') ||
        event.target.closest('.shm-modal-ok')
      ) {
        closeModal()
      }
    })

    root.querySelector('[data-help]')?.addEventListener('click', () => {
      showMessage('需要帮助', '请前往校医院一楼服务台咨询值班人员。')
    })

    root.querySelectorAll('[data-notice]').forEach((row) => {
      const notice = data.notices?.[Number(row.dataset.notice)]
      if (!notice) return
      const open = () => showMessage(notice.title, notice.text)
      row.addEventListener('click', open)
      row.addEventListener('keydown', (event) => {
        if (event.key === 'Enter' || event.key === ' ') {
          event.preventDefault()
          open()
        }
      })
    })

    root.querySelector('.shm-bell')?.addEventListener('click', () => {
      const messages = [
        ...(data.notices || []).map((row) => ({ id: row.id, text: row.title + '：' + row.text })),
        ...(data.consults || []).filter((row) => row.answer).map((row) => ({ id: row.id, text: '医生回复：' + row.answer })),
        ...(data.reports || []).filter((row) => row.result && !row.viewed).map((row) => ({ id: row.id, text: row.name + '报告已发布，可在检查报告查看。' })),
      ]
      showMessage('消息通知', messages.map((row) => row.text).join('\n\n') || '暂无新的消息。')
      api('/portal/actions/seen', { ids: messages.map((row) => row.id) })
        .then(() => root?.querySelector('.shm-dot')?.remove()).catch(() => {})
    })

    root.querySelectorAll('[data-vaccine-book]').forEach((button) => {
      button.addEventListener('click', async () => {
        const name = button.dataset.vaccineName || '疫苗'
        const day = button.dataset.vaccineDay || ''
        button.disabled = true
        button.setAttribute('aria-busy', 'true')
        button.textContent = '预约中...'
        try {
          await api('/portal/actions/vaccination', { id: button.dataset.vaccineBook })
          if (await refreshAfterAction(button)) showMessage('预约成功', `${name} 已预约 ${day}，请按日期到校医院预防接种门诊接种。`)
        } catch (error) {
          showMessage('预约失败', error.message)
          button.disabled = false
          button.removeAttribute('aria-busy')
          button.textContent = '立即预约'
        }
      })
    })

    root.querySelectorAll('[data-vaccine-cancel]').forEach((button) => {
      button.addEventListener('click', async () => {
        const name = button.dataset.vaccineName || '疫苗'
        button.disabled = true
        button.setAttribute('aria-busy', 'true')
        button.textContent = '取消中...'
        try {
          await api('/portal/actions/vaccination', { id: button.dataset.vaccineCancel, cancel: true })
          if (await refreshAfterAction(button)) showMessage('已取消预约', `${name} 的接种预约已取消。`)
        } catch (error) {
          showMessage('取消失败', error.message)
          button.disabled = false
          button.removeAttribute('aria-busy')
          button.textContent = '取消预约'
        }
      })
    })

    const examForm = root.querySelector('[data-exam-form]')
    if (examForm) {
      examForm.addEventListener('input', () => { examForm.dataset.draft = '1' })
      examForm.addEventListener('submit', async (event) => {
        event.preventDefault()
        const submit = examForm.querySelector('button[type="submit"]')
        const day = examForm.elements.day.value
        const packageName = examForm.elements.package.value
        const note = examForm.elements.note.value.trim()
        const items = [...examForm.querySelectorAll('input[name="items"]:checked')].map(
          (input) => input.value,
        )
        if (!day) {
          showMessage('预约失败', '请选择体检日期。')
          return
        }
        if (!items.length) {
          showMessage('预约失败', '请至少选择一个体检项目。')
          return
        }
        submit.disabled = true
        submit.setAttribute('aria-busy', 'true')
        submit.textContent = '提交中...'
        try {
          await api('/portal/actions/exam-book', { day, package: packageName, note, items })
          if (await refreshAfterAction(submit)) showMessage('预约成功', `${day} ${packageName} 已登记，请当天到校医院体检中心报到。`)
        } catch (error) {
          showMessage('预约失败', error.message)
          submit.disabled = false
          submit.removeAttribute('aria-busy')
          submit.textContent = '提交预约'
        }
      })
    }

    root.querySelector('.shm-logout')?.addEventListener('click', async () => {
      try {
        await signOut()
      } catch (error) {
        showMessage('退出失败', error.message)
      }
    })
  }

  function unmount() {
    if (root) {
      root.remove()
      root = null
    }
    dataDirty = false
    document.body.classList.remove('shm-active')
  }

  function removeSubpageShell() {
    document.body.classList.remove('shm-subpage')
    document.querySelectorAll('.shm-side-embedded').forEach((element) => element.remove())
    document.querySelectorAll('.shm-ustb-hero').forEach((element) => {
      element.classList.remove('shm-ustb-hero')
      element.style.backgroundImage = ''
      delete element.dataset.ustbPath
    })
  }

  function ensureSubpageShell() {
    const side = document.querySelector('.portal-side')
    if (!side) return
    document.body.classList.add('shm-subpage')

    let box = side.querySelector('.shm-side-embedded')
    if (!box) {
      box = document.createElement('div')
      box.className = 'shm-side-embedded'
      side.append(box)
    }

    const path = studentPath()
    if (box.dataset.path !== path) {
      box.dataset.path = path
      box.innerHTML = `<nav class="shm-nav" aria-label="主导航">${navHtml(path)}</nav>${HELP_HTML}`
      box.querySelector('[data-help]')?.addEventListener('click', () => {
        showMessage('需要帮助', '请前往校医院一楼服务台咨询值班人员。')
      })
    }

    ensureSubpageHero()
  }

  function mount() {
    if (root || !cachedData) return
    document.body.classList.add('shm-active')
    root = document.createElement('div')
    root.id = 'shm-root'
    root.className = 'shm-root'
    root.dataset.url = currentUrl()
    document.body.append(root)
    cachedAvatar = document.querySelector('.portal-user img')?.getAttribute('src') || FALLBACK_AVATAR
    render()
  }

  function render() {
    dataDirty = false
    root.innerHTML = buildPage(cachedData, cachedAvatar)
    bind(cachedData)
  }

  async function refreshAfterAction(button) {
    await new Promise((resolve) => {
      window.dispatchEvent(new CustomEvent('clinic:refresh', { detail: resolve }))
    })
    if (!root?.contains(button) || root.dataset.url !== currentUrl()) return false
    render()
    return true
  }

  function check() {
    if (!isStudentArea() || !cachedToken || cachedToken !== sessionKey()) {
      unmount()
      if (document.body.classList.contains('shm-subpage')) removeSubpageShell()
      return
    }

    if (isHome()) {
      if (document.body.classList.contains('shm-subpage')) removeSubpageShell()
      if (root?.dataset.url === currentUrl()) {
        if (dataDirty && !root.querySelector('.shm-modal:not([hidden]), .shm-side.is-open, form[data-draft], [aria-busy="true"]') &&
            !root.querySelector('form')?.contains(document.activeElement)) {
          const scrollY = window.scrollY
          render()
          window.scrollTo(0, scrollY)
        }
        return
      }
      if (root) unmount()
      mount()
      return
    }

    unmount()
    ensureSubpageShell()
  }

  function start() {
    window.addEventListener('clinic:snapshot', applySharedSnapshot)
    window.addEventListener('clinic:route', check)
    document.body.dataset.studentHomeVersion = VERSION
    console.info('[student-home-v2]', VERSION)
    document.addEventListener('click', handleLinkClick, true)
    if (pollTimer) window.clearInterval(pollTimer)
    if (
      isStudentArea() &&
      !isHome() &&
      studentPath() !== '/student/consult' &&
      sessionKey()
    ) {
      document.body.classList.add('shm-subpage')
    }
    check()
    pollTimer = window.setInterval(check, 300)
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', start, { once: true })
  } else {
    start()
  }
})()
