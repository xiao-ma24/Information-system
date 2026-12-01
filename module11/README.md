# 11 组图书馆管理

总系统入口为 `/m11/`。前端和后端打包在同一个 Spring Boot JAR 中；11 组保留自己的登录页面和图书馆角色权限。

构建：

```sh
npm --prefix module11/source/frontend ci
npm --prefix module11/source/frontend run build
mvn -f module11/source/backend/pom.xml -DskipTests package
```

服务使用 `DB_URL`、`DB_USER`、`DB_PASSWORD` 连接已有 `library_mgmt` 库，`PORT` 默认在现网设置为 `18011`。共享数据库环境应设置 `APP_DUE_REMINDER_ENABLED=false`、`APP_RESERVATION_EXPIRY_ENABLED=false` 和 `APP_SEAT_TIMEOUT_ENABLED=false`，避免重复调度。`database/` 中的建表和历史迁移脚本仅用于空库或按实际缺失项迁移，不应对现有库整批重跑。

总系统网关剥离 `/m11` 前缀后把请求转发给 11 组服务。验证入口为 `/m11/`，数据库连通性接口为 `/m11/api/health`。
