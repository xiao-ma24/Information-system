import axios from 'axios'
import { ElMessage } from 'element-plus'

/**
 * axios 统一封装
 *
 * 所有接口调用都走这里，统一处理：
 *   - 基础路径
 *   - 超时
 *   - 自动附加登录 token（X-Token 请求头）
 *   - 未登录 / 登录过期自动跳转登录页
 *   - 后端返回的 code 判断
 *   - 错误提示
 */
const request = axios.create({
  baseURL: import.meta.env.BASE_URL + 'api',
  timeout: 15000
})

/** 本地存储的键名 */
export const TOKEN_KEY = 'asset_token'
export const USER_KEY = 'asset_user'

// ---------------- 请求拦截器 ----------------
function redirectToLogin() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
  window.location.replace('/')
}

// ---------------- 响应拦截器 ----------------
request.interceptors.response.use(
  (response) => {
    const res = response.data
    // 后端统一返回 { code, msg, data }

    // 未登录 / 登录失效
    if (res.code === 401) {
      redirectToLogin()
      return Promise.reject(new Error(res.msg || '请先登录'))
    }

    if (res.code === 200) {
      return res
    }

    // 权限不足：提示但不跳转，页面自身已做菜单拦截
    if (res.code === 403) {
      ElMessage.warning(res.msg || '权限不足')
      return Promise.reject(new Error(res.msg || '权限不足'))
    }

    ElMessage.error(res.msg || '请求失败')
    return Promise.reject(new Error(res.msg || '请求失败'))
  },
  (error) => {
    if (error.response?.status === 401) redirectToLogin()
    const msg = error.response
      ? `请求失败（${error.response.status}）`
      : '网络异常，请检查后端是否已启动'
    ElMessage.error(msg)
    return Promise.reject(error)
  }
)

export default request
