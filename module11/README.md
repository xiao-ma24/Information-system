# 11 组图书馆管理

总系统入口为 `/m11/`。2026-12-02 的校园统一登录更新包位于 `deploy/`：前端和后端打包在同一个 `m11-backend.jar` 中，使用总系统登录身份，不再显示图书馆独立登录页。部署时将该 JAR 放到服务器 `module11/source/backend/target/`，安装 `deploy/m11-auth-loopback.conf` 并重载 Nginx，将 `SPRING_PROFILES_ACTIVE=campus`、`CAMPUS_AUTH_ME_URL=http://127.0.0.1:8091/api/auth/me` 配入 11 组服务环境。8091 仅监听本机，将 Java 客户端的回查请求以 HTTP/1.1 转给总系统网关 8090；网关再把当前标签页 Cookie 转换为认证服务会话。直连认证服务端口 18080 会误判为未登录，直连网关 8090 则会因 Java 的 h2c 升级请求收到 404。

在现有 `library_mgmt` 库执行 `database/migrations/20261202_campus_demo_bindings.sql`，补齐演示账号的读者档案及馆员授权。完整步骤见 `deploy/校园统一登录部署.md`。本次交付包只含构建好的 JAR、SQL 和说明；下面的源码仍是上一版，不能用它重新构建来替换该 JAR，待 11 组补交同版本源码后再同步。

构建：

```sh
npm --prefix module11/source/frontend ci
npm --prefix module11/source/frontend run build
mvn -f module11/source/backend/pom.xml -DskipTests package
```

服务使用 `DB_URL`、`DB_USER`、`DB_PASSWORD` 连接已有 `library_mgmt` 库，`PORT` 默认在现网设置为 `18011`。共享数据库环境应设置 `APP_DUE_REMINDER_ENABLED=false`、`APP_RESERVATION_EXPIRY_ENABLED=false` 和 `APP_SEAT_TIMEOUT_ENABLED=false`，避免重复调度。`database/` 中的建表和历史迁移脚本仅用于空库或按实际缺失项迁移，不应对现有库整批重跑。

总系统网关剥离 `/m11` 前缀后把请求转发给 11 组服务。验证入口为 `/m11/`，数据库连通性接口为 `/m11/api/health`。
