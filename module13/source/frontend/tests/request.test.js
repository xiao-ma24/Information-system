import { afterEach, mock, test } from "node:test";
import assert from "node:assert/strict";
import { ApiError, request } from "../src/api/request.js";
import { getBackendHealth } from "../src/api/health.js";

function reply(data, status = 200, code = "OK", errors = {}) {
  return new Response(JSON.stringify({ code, message: code === "OK" ? "请求成功" : "请求失败", data, errors }), {
    status, headers: { "Content-Type": "application/json" },
  });
}

afterEach(() => mock.restoreAll());

test("GET unwraps data and always uses same-origin credentials", async () => {
  const fetch = mock.method(globalThis, "fetch", async () => reply({ id: "a" }));
  assert.deepEqual(await request("/api/auth/me", { credentials: "omit" }), { id: "a" });
  const [path, options] = fetch.mock.calls[0].arguments;
  assert.equal(path, "/api/auth/me");
  assert.equal(options.credentials, "same-origin");
  assert.equal(options.redirect, "error");
  assert.equal(options.headers.get("Accept"), "application/json");
});

test("health uses the shared wrapper and reads data.status", async () => {
  mock.method(globalThis, "fetch", async () => reply({ status: "UP" }));
  assert.deepEqual(await getBackendHealth(), { status: "UP" });
});

test("POST obtains CSRF for current session before sending JSON", async () => {
  const fetch = mock.method(globalThis, "fetch", async (path) => path === "/api/auth/csrf"
    ? reply({ headerName: "X-CSRF-TOKEN", token: "test-csrf" }) : reply({ persisted: false }));
  assert.deepEqual(await request("/api/scaffold/m1/plans/preview", { method: "POST", json: { title: "计划" } }),
    { persisted: false });
  assert.equal(fetch.mock.callCount(), 2);
  const [, options] = fetch.mock.calls[1].arguments;
  assert.equal(options.headers.get("X-CSRF-TOKEN"), "test-csrf");
  assert.equal(options.headers.get("Content-Type"), "application/json");
  assert.equal(options.body, JSON.stringify({ title: "计划" }));
  assert.equal(options.credentials, "same-origin");
});

test("upload body is preserved without forcing JSON content type", async () => {
  const fetch = mock.method(globalThis, "fetch", async (path) => path === "/api/auth/csrf"
    ? reply({ headerName: "X-CSRF-TOKEN", token: "test-csrf" }) : reply(null));
  const body = new FormData();
  body.append("description", "材料");
  await request("/api/upload", { method: "POST", body });
  const options = fetch.mock.calls[1].arguments[1];
  assert.equal(options.body, body);
  assert.equal(options.headers.has("Content-Type"), false);
});

test("401 emits an event for the application login handler", async (t) => {
  const previousWindow = globalThis.window;
  globalThis.window = new EventTarget();
  t.after(() => { if (previousWindow === undefined) delete globalThis.window; else globalThis.window = previousWindow; });
  let event;
  window.addEventListener("api:unauthenticated", (value) => { event = value; });
  mock.method(globalThis, "fetch", async () => reply(null, 401, "UNAUTHENTICATED"));
  await assert.rejects(request("/api/auth/me"), (error) => error instanceof ApiError
    && error.status === 401 && error.message === "请先登录");
  assert.equal(event.detail.code, "UNAUTHENTICATED");
});

test("403 preserves forbidden status and notifies the caller", async (t) => {
  const previousWindow = globalThis.window;
  globalThis.window = new EventTarget();
  t.after(() => { if (previousWindow === undefined) delete globalThis.window; else globalThis.window = previousWindow; });
  let event;
  window.addEventListener("api:forbidden", (value) => { event = value; });
  mock.method(globalThis, "fetch", async () => reply(null, 403, "FORBIDDEN"));
  await assert.rejects(request("/api/private"), (error) => error.status === 403 && error.code === "FORBIDDEN");
  assert.equal(event.detail.status, 403);
});

test("validation errors expose field names for form feedback", async () => {
  mock.method(globalThis, "fetch", async () => reply(null, 400, "VALIDATION_ERROR", { title: "请填写名称" }));
  await assert.rejects(request("/api/example"), (error) => error.code === "VALIDATION_ERROR"
    && error.errors.title === "请填写名称");
});

test("network failures become a usable error without exposing internal details", async () => {
  mock.method(globalThis, "fetch", async () => { throw new TypeError("internal-network-detail"); });
  await assert.rejects(request("/api/example"), (error) => error.code === "NETWORK_ERROR"
    && error.status === 0 && !error.message.includes("internal-network-detail"));
});

test("caller cancellation remains an AbortError", async () => {
  const abort = new DOMException("cancelled", "AbortError");
  mock.method(globalThis, "fetch", async () => { throw abort; });
  await assert.rejects(request("/api/example"), (error) => error === abort);
});

test("cancellation while reading response body remains an AbortError", async () => {
  const abort = new DOMException("cancelled", "AbortError");
  mock.method(globalThis, "fetch", async () => ({ ok: true, status: 200, json: async () => { throw abort; } }));
  await assert.rejects(request("/api/example"), (error) => error === abort);
});

test("proxy HTML error is hidden and keeps HTTP status", async () => {
  mock.method(globalThis, "fetch", async () => new Response("<html>internal-proxy-detail</html>", { status: 502 }));
  await assert.rejects(request("/api/example"), (error) => error.status === 502
    && error.code === "HTTP_502" && !error.message.includes("internal-proxy-detail"));
});

test("successful but malformed response is rejected", async () => {
  mock.method(globalThis, "fetch", async () => new Response("<html>not an API response</html>"));
  await assert.rejects(request("/api/example"), (error) => error.code === "INVALID_RESPONSE");
});

test("external and normalized non-API paths are rejected before network access", async () => {
  const fetch = mock.method(globalThis, "fetch", async () => reply(null));
  for (const path of ["https://external.invalid/api/example", "//external.invalid/api/example", "/api/../private", "/api/\\external"]) {
    await assert.rejects(request(path), TypeError);
  }
  assert.equal(fetch.mock.callCount(), 0);
});

test("missing CSRF token stops the mutation", async () => {
  const fetch = mock.method(globalThis, "fetch", async () => reply({}));
  await assert.rejects(request("/api/example", { method: "DELETE" }), (error) => error.code === "INVALID_RESPONSE");
  assert.equal(fetch.mock.callCount(), 1);
});

test("failed mutation is not automatically retried", async () => {
  const fetch = mock.method(globalThis, "fetch", async (path) => path === "/api/auth/csrf"
    ? reply({ headerName: "X-CSRF-TOKEN", token: "test-csrf" }) : reply(null, 403, "CSRF_INVALID"));
  await assert.rejects(request("/api/example", { method: "POST", json: {} }), (error) => error.code === "CSRF_INVALID");
  assert.equal(fetch.mock.callCount(), 2);
});

test("JSON and raw body cannot accidentally override one another", async () => {
  const fetch = mock.method(globalThis, "fetch", async () => reply(null));
  await assert.rejects(request("/api/example", { method: "POST", json: {}, body: "raw" }), TypeError);
  assert.equal(fetch.mock.callCount(), 0);
});
