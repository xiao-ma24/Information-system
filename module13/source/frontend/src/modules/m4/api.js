import { request } from "../../api/request.js";

const base = "/api/m4/master/applications";
const scoped = (path, { unitId, batchId }) =>
  path + "?" + new URLSearchParams({ unitId, batchId });

export const listApplications = (scope) => request(scoped(base, scope));
export const applicationDetails = (scope, id) => request(scoped(base + "/" + id, scope));
export const intakeHistory = (scope, id) => request(scoped(base + "/" + id + "/intake", scope));
export const reviewEligibility = (scope, id, json) =>
  request(scoped(base + "/" + id + "/eligibility", scope), { method: "POST", json });
export const registerScore = (scope, id, json) =>
  request(scoped(base + "/" + id + "/scores", scope), { method: "POST", json });
