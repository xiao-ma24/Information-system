# 15 组对外交流系统接入

本目录保留 15 组提交的前后端源码和数据库结构。原始 `dist` 与 JAR 是交付产物；集成时重新构建源码。

## 部署

1. 在 MySQL 8 中创建 `external_exchange_mgmt`，先检查现有表，再执行 `backend/src/main/resources/schema.sql`。演示数据需单独审查后才导入 `database/seed.sql`。
2. 在统一认证的 `account` 库按需执行 `../../sql/demo-accounts-m15.sql`。这些只是演示身份，正式部署应更改口令。
3. 构建后端：在 `backend/` 运行 `mvn package`，要求 JDK 17。将 `DB_URL`、`DB_USER`、`DB_PASSWORD`、`AUTH_INTERNAL_SECRET` 设置为环境变量；与统一认证服务使用同一个内部密钥。设置 `PORT=18015`，后端默认只监听 `127.0.0.1`。
4. 在 `frontend/` 运行 `npm ci && npm run build`，将 `dist/` 放在 `/srv/campus/m15/`。把 `deploy/nginx.conf` 中的两个 location 加入统一入口的 HTTPS server 块。
5. 先启动统一认证，再启动 15 组后端；门户卡片指向 `/modules/m15/`，业务请求走 `/api/m15/v1/**`。

前端使用 `/api/auth/me` 确认统一会话，不再使用浏览器内的模拟登录信息。后端对受保护的 `/api/v1/**` 请求调用统一认证服务核验 Cookie。访客查看公告与提交申请的接口仍公开，以保留原业务入口。

## 验收状态

- 前端可构建且静态资源已改为 `/modules/m15/` 子路径。
- 需要运行 MySQL、认证服务及 15 组后端后，逐角色验证所有业务菜单、写入归属与数据范围。当前源码的业务 Controller 多处读取请求体中的 `studentId` / `empId`，在完成服务端身份归属校验前，不应把此模块作为已验收的公网业务服务。
