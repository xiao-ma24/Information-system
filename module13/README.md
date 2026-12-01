# 13 组研究生管理

统一门户的「研究生管理」入口位于 `/m13/`，包括培养、学位、奖助和招生四块业务。统一认证确认登录人，M13 的账号权限库提供业务 ID、指导关系、管理单位、入学批次和业务权限。

## 构建

使用 JDK 21、Maven 3.9、Node.js 22.18+ 或 24+。在仓库根目录执行。

```sh
npm --prefix module13/source/frontend ci
npm --prefix module13/source/frontend test
npm --prefix module13/source/frontend run build:campus
mvn -f module13/source/backend/pom.xml clean verify
```

`module13/source/backend/target/m13-backend.jar` 包含 Spring Boot 后端、门户版前端和仓库的统一认证客户端。

## 数据库和账号

M13 使用独立的账号权限库 `m13_auth` 和业务库 `m13_business`。两个库可位于不同的 MySQL 8 实例。主站另用自己的 `account` 库。

| 脚本 | 执行环境 |
| --- | --- |
| [init-auth.sql](database/init-auth.sql) | 新建的空 M13 演示账号权限库，包含四张授权表和七个课堂账号 |
| [init-business.sql](database/init-business.sql) | 新建的空 M13 业务库 |
| [optional-demo.sql](database/optional-demo.sql) | 可选的导师、培养、奖助和招生课堂数据 |

已有业务库的升级按实际迁移记录核对 `source/backend/database/` 中的原始脚本。启动应用时从配置的两个库读取数据。

统一账号的 `login_name` 对应 M13 已启用账号的 `username`。当统一账号填写了 `business_id` 时，该值需与 M13 中的学号或工号一致。统一角色 `STUDENT`、`TEACHER`、`M13_ADMIN` 分别匹配 M13 学生、老师、研究生院管理员。管理员的操作权限与数据范围来自 M13 授权记录。

两个账号库在同一实例时，可在演示环境设置 `@m13_password_hash` 后执行 [统一演示账号脚本](../sql/provision-demo-accounts-m13.sql)。脚本保留已有同名账号的配置。正式环境由账号管理员按上述关系配置启用的账号。

## 启动

在 M13 的进程环境中配置以下变量。

| 变量 | 用途 |
| --- | --- |
| `DB_URL`、`DB_USERNAME`、`DB_PASSWORD` | M13 账号权限库 |
| `CLOUD_DB_URL`、`CLOUD_DB_USER`、`CLOUD_DB_PASSWORD` | M13 业务库 |
| `AUTH_INTERNAL_SECRET` | 与主站认证服务一致的内部密钥 |
| `AUTH_SERVICE_URL` | 默认 `http://127.0.0.1:18080` |
| `PORT` | 默认 `18013`。修改时同步设置网关的 `M13_PORT` |
| `M13_BIND_ADDRESS` | 默认 `127.0.0.1` |
| `SESSION_COOKIE_SECURE` | HTTPS 部署设置为 `true` |

先启动 [校园统一认证服务](../README.md#快速开始)，然后分别启动 M13 和仓库网关。

```sh
java -jar module13/source/backend/target/m13-backend.jar --spring.profiles.active=campus
node deploy/public-gateway.mjs
```

打开 `http://127.0.0.1:8090/`，统一登录后点击「研究生管理」。`campus` profile 同时启用账号和业务库连接。M13 核验 `CAMPUS_SESSION`，修改业务数据时还会使用模块的 CSRF 令牌。模块退出会结束校园统一会话。

## 总系统发布

总系统使用 `deploy/campus-run.sh m13` 启动 M13。将程序和构建产物放在同一发布目录，令 `CAMPUS_SOURCE_ROOT` 指向该目录，并准备运行目录 `/srv/campus/data/m13`。M13 服务的环境文件使用上表变量。系统默认 Java 低于 21 时，给 M13 服务设置 `M13_JAVA_BIN` 为 JDK 21 的 `java` 路径。

按现有 systemd 模板启动 `campus@m13`。同一发布版本的 `campus@auth` 使用重新打包的门户，`campus@gateway` 使用更新后的网关。先检查 `/m13/api/health` 返回 `data.status=UP`，再在统一门户登录进入模块。卡片显示「服务待启动」时，可检查 M13 服务日志、前端是否打入 JAR、Java 版本和两个数据库连接。

## 单独开发

在独立环境使用两个 M13 数据库，后端选择 `auth-mysql,cloud-mysql,in-memory` profiles，前端用 Vite 的根路径版。后端默认监听 `18080`，Vite 默认监听 `5173`。

```sh
java -jar module13/source/backend/target/m13-backend.jar --spring.profiles.active=auth-mysql,cloud-mysql,in-memory
npm --prefix module13/source/frontend run dev
```

独立版支持原本的 M13 本地登录。前端 `npm run build` 生成 `dist/standalone`。
