# 第四组登录认证处理说明

当前系统以工号登录，使用 Spring Security 服务端会话和浏览器 Cookie。统一认证由 DBA 在集成阶段提供组件，本说明列出本组现有实现及需要联调的边界。

## 现有文件与接口

| 内容 | 文件或入口 |
|---|---|
| 登录页面与首次改密界面 | `frontend/src/App.vue` |
| 前端统一请求、登录、退出与会话初始化 | `frontend/src/api.js` |
| 登录过滤器、密码核验、会话状态检查 | `backend/src/main/java/cn/faculty/Security.java` 的 `Security` 类 |
| 登录接口 | `POST /api/v1/auth/login`，表单 `username` 填工号，`password` 填密码 |
| 当前用户接口 | 同文件 `SessionApi.me()`，`GET /api/v1/auth/me` |
| CSRF初始化 | `GET /api/v1/auth/csrf` |
| 修改密码、退出 | `POST /api/v1/auth/password`、`POST /api/v1/auth/logout` |
| 角色与机构权限统一计算 | `Core.access(actor)`，读取当前有效 `t_user_scope` |

## 用户信息保存位置

`t_user` 保存工号账号、BCrypt密码摘要、状态和版本；`t_employee` 保存关联的人事档案；`t_user_scope` 保存一人多角色及本人、机构、下级机构或全校授权范围。

登录凭证保存在服务端 HttpSession，由 `FACULTY_SESSION` Cookie 关联，默认30分钟失效。Cookie为HttpOnly、SameSite=Lax，HTTPS部署时开启Secure。HttpSession中的账号版本与数据库版本比较，停用、改密或有关异动导致版本变化时，旧会话返回401。会话没有存入共享Redis，多应用实例或重启后的会话策略需集成时安排。

前端仅在 Vue `session` 响应式对象中保存页面需要的当前用户及参考数据，刷新后重新调用 `/auth/me`。没有把登录凭证或密码放入 localStorage、sessionStorage 或页面URL。

## 后端取得当前用户

业务接口使用 Spring Security 注入的 `Authentication`，通过 `auth.getName()` 取得当前工号，再调用 `Core.access(actor)`统一校验角色与机构范围。各Controller不自行解析Cookie或Bearer令牌。

现有实现没有教程示例名称为 `CurrentUserService` 的接口，但当前用户认证主体已经由 Spring Security 统一提供，教程将该封装列为建议，已实现登录不需为名称返工。后续DBA适配器应把统一身份验证结果转换为已验证的工号认证主体；本地业务的机构范围和多角色授权仍需保留。

## 前端凭证及错误处理

所有API请求集中在 `frontend/src/api.js`，显式设置 `credentials: 'same-origin'`，由浏览器自动附加同源Cookie。写请求通过同一封装先取CSRF令牌并附加指定请求头；业务页面不手工处理登录凭证。

未登录或账号会话版本失效返回401，封装统一清空前端用户、参考数据和旧CSRF令牌，由 `App.vue`显示本地登录界面。权限不足返回403；缺少或失效的CSRF令牌也返回403。健康检查在服务未就绪时可能返回503，这与统一认证服务的503处理不是同一业务。

## 统一认证集成时的工作

DBA提供核验组件后，核对Cookie名称、域、路径、用户字段与退出策略，将统一用户映射到 `t_employee.emp_id`，再适配 `Security` 中的认证入口、账号版本检查及 `/auth/me`。目前会话状态检查依赖本组HttpSession，不能仅换一个Cookie名称就认为接入完成。

前端401处理最终应转到DBA给定的统一登录地址，本地开发仍可保留本组工号登录。需要同时核对统一CSRF方案；不能因统一登录而直接去掉写请求保护。跨域方式不在当前同源约定内，若域名不同还需明确Cookie范围、CORS与credentials策略。
