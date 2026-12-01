import { bindTabSession, newTabSession, rememberTabSession, tabSessionHeaders } from './campus-session.js';

const form = document.querySelector('#login');
const error = document.querySelector('#error');
const feedback = error.parentElement;
const password = form.elements.namedItem('password');
const passwordToggle = form.querySelector('.password-toggle');
const submit = form.querySelector('button[type="submit"]');
const submitLabel = submit.querySelector('.submit-label');
const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)');

passwordToggle.addEventListener('click', () => {
  const showPassword = password.type === 'password';
  password.type = showPassword ? 'text' : 'password';
  passwordToggle.setAttribute('aria-pressed', String(showPassword));
});
passwordToggle.hidden = false;

function setSubmitting(submitting) {
  submit.disabled = submitting;
  submit.classList.toggle('is-loading', submitting);
  submit.setAttribute('aria-busy', String(submitting));
  submitLabel.textContent = submitting ? '正在验证登录…' : '登录';
}

function showError(message) {
  error.textContent = message;

  if (!reducedMotion.matches) {
    feedback.animate?.([
      { transform: 'translateX(0)' },
      { transform: 'translateX(-3px)' },
      { transform: 'translateX(3px)' },
      { transform: 'translateX(0)' }
    ], { duration: 220, easing: 'ease-out' });
  }
}

form.addEventListener('input', () => {
  error.textContent = '';
});

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  if (submit.disabled) return;

  error.textContent = '';
  setSubmitting(true);

  try {
    const slot = newTabSession();
    await bindTabSession(slot);
    const response = await fetch('/api/auth/login', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', ...tabSessionHeaders(slot) },
      credentials: 'same-origin',
      body: JSON.stringify(Object.fromEntries(new FormData(form)))
    });
    if (response.ok) {
      rememberTabSession(slot);
      location.assign('/portal.html');
      return;
    }
    showError(response.status === 401
      ? '账号或密码不正确，请重试。'
      : '登录服务暂时不可用，请稍后重试。');
  } catch {
    showError('无法连接登录服务，请检查网络。');
  } finally {
    setSubmitting(false);
  }
});

