import { moduleApiPath } from './deployment.js';

export class ApiError extends Error {
  constructor(message, { status = 0, code = "REQUEST_ERROR", errors = {}, cause } = {}) {
    super(message, { cause });
    this.name = "ApiError";
    this.status = status;
    this.code = code;
    this.errors = errors;
  }
}

function notify(type, error) {
  if (typeof window !== "undefined") {
    window.dispatchEvent(new CustomEvent(type, { detail: error }));
  }
}

function checkPath(path) {
  // 仅接受本组 API 的绝对路径，不允许把 Cookie 或 CSRF 信息发往外部地址。
  if (typeof path !== "string" || !path.startsWith("/api/") || path.includes("\\")) {
    throw new TypeError("请求地址必须位于 /api/ 下");
  }
  const url = new URL(path, "https://local.invalid");
  if (url.origin !== "https://local.invalid" || !url.pathname.startsWith("/api/")) {
    throw new TypeError("请求地址必须位于 /api/ 下");
  }
}

async function send(path, options) {
  let response;
  try {
    response = await fetch(moduleApiPath(path), { ...options, credentials: "same-origin", redirect: "error" });
  } catch (cause) {
    if (cause?.name === "AbortError" || cause?.name === "TimeoutError") throw cause;
    throw new ApiError("无法连接服务，请稍后重试", { code: "NETWORK_ERROR", cause });
  }

  let payload;
  try {
    payload = await response.json();
  } catch (cause) {
    if (cause?.name === "AbortError" || cause?.name === "TimeoutError") throw cause;
    // 不把代理错误页、HTML 或服务器内部错误原文展示给用户。
  }
  const valid = payload && typeof payload === "object"
    && typeof payload.code === "string" && typeof payload.message === "string";
  if (!response.ok || (valid && payload.code !== "OK")) {
    const message = response.status === 401 ? (valid && payload.code === 'INVALID_CREDENTIALS' ? '账号或密码不正确' : "请先登录")
      : response.status === 403 ? "无权办理此操作或访问该记录"
        : valid ? payload.message : "服务暂时无法处理，请稍后重试";
    const error = new ApiError(message, {
      status: response.status,
      code: valid ? payload.code : `HTTP_${response.status}`,
      errors: valid && payload.errors && typeof payload.errors === "object" ? payload.errors : {},
    });
    if (response.status === 401) notify("api:unauthenticated", error);
    if (response.status === 403) notify("api:forbidden", error);
    throw error;
  }
  if (!valid) {
    throw new ApiError("服务响应格式不正确", { status: response.status, code: "INVALID_RESPONSE" });
  }
  return payload.data;
}

export async function request(path, { json, ...options } = {}) {
  checkPath(path);
  if (json !== undefined && options.body !== undefined) {
    throw new TypeError("json 与 body 不能同时设置");
  }
  const headers = new Headers(options.headers);
  headers.set("Accept", "application/json");
  if (json !== undefined) {
    headers.set("Content-Type", "application/json");
    options.body = JSON.stringify(json);
  }
  const method = (options.method ?? "GET").toUpperCase();
  if (!["GET", "HEAD", "OPTIONS"].includes(method)) {
    // 每次修改请求前读取当前会话令牌，避免登录切换后复用失效令牌；不自动重试修改请求。
    const csrf = await send("/api/auth/csrf", { signal: options.signal });
    if (!csrf || csrf.headerName !== "X-CSRF-TOKEN" || typeof csrf.token !== "string" || !csrf.token) {
      throw new ApiError("请求校验信息不完整", { code: "INVALID_RESPONSE" });
    }
    headers.set(csrf.headerName, csrf.token);
  }
  return send(path, { ...options, method, headers });
}
