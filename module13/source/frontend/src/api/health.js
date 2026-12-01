import { request } from "./request.js";

export async function getBackendHealth() {
  const result = await request("/api/health", {
    signal: AbortSignal.timeout(8000),
  });
  if (result.status !== "UP") throw new Error("后端暂未就绪");
  return result;
}
