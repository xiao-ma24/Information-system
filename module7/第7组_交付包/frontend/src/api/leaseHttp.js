import request from './request'

/**
 * 周转住房模块专用的 HTTP 客户端
 * <p>
 * 本模块最初来自独立项目，自建了一套 axios 实例。
 * 并入本组系统后做了两轮调整：
 * <ol>
 *   <li>第一次：全站不做登录，删掉了 token 注入与 401 处理；</li>
 *   <li>第二次：全站启用登录鉴权，本模块又需要带上 token。</li>
 * </ol>
 * 现在直接复用统一的 {@link request}：
 * <ul>
 *   <li>自动附加 X-Token 请求头</li>
 *   <li>401 自动跳登录页</li>
 *   <li>403 提示权限不足</li>
 *   <li>返回结构统一解包为 data（调用方不用再取 .data）</li>
 * </ul>
 * 保留这个文件是为了不改动周转住房模块里 10 个页面的 import 路径。
 */
const http = {
  get(url, config) {
    return request.get(url, config).then((res) => res.data)
  },
  post(url, data, config) {
    return request.post(url, data, config).then((res) => res.data)
  },
  put(url, data, config) {
    return request.put(url, data, config).then((res) => res.data)
  },
  delete(url, config) {
    return request.delete(url, config).then((res) => res.data)
  }
}

export default http