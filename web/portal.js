import { bindTabSession, forgetTabSession, tabSessionHeaders } from './campus-session.js';

const MODULES = [
  { no: '01', name: '学籍管理', desc: '学生学籍、行政班与学籍异动', url: '/m01/' },
  { no: '02', name: '专业设置及排课', desc: '专业、课程目录与教学班安排', url: '/m02/' },
  { no: '03', name: '选课及成绩管理', desc: '选课、退选与成绩发布', url: '/m03/' },
  { no: '04', name: '师资管理', desc: '教职工信息与岗位变动', url: '/m04/' },
  { no: '05', name: '财务管理', desc: '缴费、报销、预算与工资条', url: '/m05/' },
  { no: '06', name: '社团管理', desc: '社团、活动与公益工时', url: '/m06/' },
  { no: '07', name: '固定资产管理', desc: '楼宇、房间与设备台账', url: '/m07/' },
  { no: '08', name: '物资管理', desc: '物资目录、出入库与库存', url: '/m08/' },
  { no: '09', name: '实验室管理', desc: '实验室状态、容量与预约', url: '/m09/' },
  { no: '10', name: '科研管理', desc: '项目申报、立项与经费', url: '/m10/' },
  { no: '11', name: '图书馆管理', desc: '借阅、逾期与罚款', url: '/m11/' },
  { no: '12', name: '校医院管理', desc: '挂号、就诊与收费', url: '/m12/' },
  { no: '13', name: '研究生管理', desc: '培养、学位、奖助与招生', url: '/m13/' },
  { no: '14', name: '后勤管理', desc: '报修、住宿、通勤与后勤业务', url: '/m14/' },
  { no: '15', name: '对外交流管理', desc: '交流项目与学生派出', url: '/modules/m15/' }
];

const ROLE_LABELS = {
  STUDENT: '学生',
  TEACHER: '教师',
  COUNSELOR: '辅导员',
  STAFF: '教职工',
  M13_ADMIN: '研究生院管理员'
};

init();

async function init() {
  let user;
  try {
    await bindTabSession();
    const response = await fetch('/api/auth/me', {
      credentials: 'same-origin', headers: tabSessionHeaders(), cache: 'no-store',
    });
    if (response.status === 401) {
      forgetTabSession();
      location.assign('/');
      return;
    }
    if (!response.ok) {
      throw new Error('me failed');
    }
    user = await response.json();
  } catch {
    showToast('无法连接认证服务，请确认后端已启动');
    return;
  }

  document.querySelector('#user-name').textContent = user.name;
  document.querySelector('#user-role').textContent = ROLE_LABELS[user.role] || user.role;
  document.querySelector('#user-id').textContent = user.business_id || user.user_id;

  document.querySelector('#logout').addEventListener('click', async () => {
    try {
      const response = await fetch('/api/auth/logout', {
        method: 'POST', credentials: 'same-origin', headers: tabSessionHeaders(),
      });
      if (!response.ok && response.status !== 401) throw new Error('logout failed');
      forgetTabSession();
      location.assign('/');
    } catch {
      showToast('退出失败，请重试。');
    }
  });

  render();
}

function render() {
  const grid = document.querySelector('#modules');
  grid.innerHTML = '';
  for (const module of MODULES) {
    const ready = Boolean(module.url);
    const card = document.createElement('button');
    card.type = 'button';
    card.dataset.module = module.no;
    card.className = ready ? 'card ready' : 'card';
    card.innerHTML = `
      <span class="state">${ready ? '已接入' : '待接入'}</span>
      <span class="no">${module.no}</span>
      <h2>${module.name}</h2>
      <p>${module.desc}</p>`;
    card.addEventListener('click', () => openModule(module));
    grid.appendChild(card);
  }
}

function openModule(module) {
  if (!module.url) {
    showToast(`${module.no} ${module.name} 尚未接入，联调后开放`);
    return;
  }
  location.assign(module.url);
}

let toastTimer;
function showToast(message) {
  const toast = document.querySelector('#toast');
  toast.textContent = message;
  toast.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toast.classList.remove('show'), 2200);
}
