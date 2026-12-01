# 07 固定资产管理

校园信息系统第 7 组，是本项目第 4 个接入统一门户的业务模块。源码位于 `第7组_交付包/backend` 和 `第7组_交付包/frontend`。

## 本地集成

1. 在 `frontend` 执行 `npm ci` 和 `npm run build`，前端路径为 `/m07/`。
2. 在 `backend` 执行 `mvn -DskipTests package`，使用 JDK 17 或以上版本运行。设置 `PORT=18007`、`DB_URL`（指向已有的 `fixed_asset_mgmt` 库）、`DB_USERNAME`、`DB_PASSWORD` 和与统一认证一致的 `AUTH_INTERNAL_SECRET`。认证服务地址由 `AUTH_SERVICE_URL` 设置，默认 `http://127.0.0.1:18080`。
3. 本地启动参数使用 `--server.address=127.0.0.1 --spring.profiles.active=integrated --spring.sql.init.mode=never`，并用 `--spring.web.resources.static-locations` 指定前端 `dist` 的文件 URI（以斜杠结尾）。
4. 在统一入口仓库以 `PORT=8097` 和 `ENABLE_MODULE07=true` 启动网关。登录后从门户进入 07。

统一会话负责确认工号，07 从资产库读取在职状态、角色和部门。联调已验证普通教职工登录、门户跳转、刷新、本人资产和申请查询、管理功能拒绝及统一退出。管理员统一账号与业务写入待验收。

此仓库包含可构建源码，原始交付包、业务库脚本和成品仍在本地归档。
