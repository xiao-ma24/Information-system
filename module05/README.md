# 05 组财务管理

校园门户的「财务管理」入口为 `/m05/`，包含缴费、报销、预算和工资条。网关将 `/m05/api/` 转发到财务后端的 `/api/`，页面和静态资源由同一个 JAR 提供。

## 构建和运行

在仓库根目录使用 JDK 17、Maven 3.9 和 Node.js 22 或更新版本。

```sh
npm --prefix module05/source/frontend ci
npm --prefix module05/source/frontend run build:campus
mvn -f module05/source/backend/pom.xml clean package
```

先启动[统一认证服务](../README.md#快速开始)，然后参照 [db.env.example](db.env.example) 为财务进程设置环境变量。`AUTH_INTERNAL_SECRET` 与认证服务一致，`DB_URL`、`DB_USER` 和 `DB_PASSWORD` 指向财务库。

```sh
java -jar module05/source/backend/target/m05-backend.jar --spring.profiles.active=campus
node deploy/public-gateway.mjs
```

在 `http://127.0.0.1:8090/` 登录后点击「财务管理」。后端默认监听 `127.0.0.1:18005`，改端口时同步设置网关的 `M05_PORT`。门户使用 `/m05/api/health` 检测财务库兼容视图，岗位由 `/m05/api/auth/me` 在会话核验后检查。

## 数据库和账号

- 新建独立的 MySQL 8 联调库时先执行 [database/schema.sql](database/schema.sql)，再按需执行 [演示种子](source/backend/src/main/resources/db/data.sql)。统一认证服务的 `account` 库独立配置。
- 校园账号 `login_name` 对应财务库 `sys_user.username`。校园账号已填写的 `business_id` 需要与财务业务编号 `sys_user.user_no` 一致。财务权限和数据范围由 `role_code` 和 `dept` 决定。
- 已有 DMS 财务库使用交付包的业务数据和兼容视图，由数据库维护人合并迁移。财务岗位记录齐全后可应用 [database/dms-accounts.sql](database/dms-accounts.sql)，它按在职或在读状态生成统一登录所需的账号和岗位视图。正式数据和账号口令脚本由原交付渠道保管。
- `campus` 配置默认使用已准备好的库。独立组内调试可使用默认 H2 配置和 Vite 本地开发服务器。
