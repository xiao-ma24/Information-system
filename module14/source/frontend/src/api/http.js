import axios from 'axios'
import { moduleBase, redirectToLogin } from '../utils/deployment'
import { clearUser } from '../utils/session'

const http = axios.create({
  baseURL: `${moduleBase}api`,
  timeout: 20000,
  withCredentials: true
})

http.interceptors.response.use(
  (response) => {
    const body = response.data
    // 后端统一返回 { code, message, data }
    if (body && typeof body.code === 'number') {
      if (body.code === 0) {
        return body.data
      }
      return Promise.reject(new Error(body.message || '请求失败'))
    }
    return body
  },
  (error) => {
    const status = error.response?.status
    const body = error.response?.data
    const message = body?.message || error.message || '网络异常，请检查后端是否已启动'

    if (status === 401) {
      clearUser()
      redirectToLogin()
    }

    // 把后端原始 message 带出去，页面上直接显示，便于调试
    const err = new Error(message)
    err.status = status
    err.code = body?.code
    return Promise.reject(err)
  }
)

export default http
