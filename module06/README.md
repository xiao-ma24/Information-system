# 06 组社团管理

校园门户的「社团管理」入口为 `/m06/`。模块包括社团档案、活动报名与签到、志愿工时、活动讨论和团委审核。

## 构建

使用 JDK 17、Maven 3.9、Node.js 22.12+ 和 npm，在仓库根目录执行。

```sh
npm --prefix module06/source/frontend ci
npm --prefix module06/source/frontend run build:campus
mvn -f module06/source/backend/pom.xml -DskipTests clean package
```

产物 `module06/source/backend/target/m06-backend.jar` 包含门户版前端、Spring Boot 后端和统一登录组件。后端测试使用 MySQL 测试库，设置下方的数据库变量后可运行 `mvn -f module06/source/backend/pom.xml test`。

## 数据库与账号

使用 MySQL 8，新建库名为 `student_club_mgmt`，字符集为 `utf8mb4`，排序规则为 `utf8mb4_0900_ai_ci`。

| 文件 | 用途 |
| --- | --- |
| [01-schema.sql](database/01-schema.sql) | 原有 17 张业务表 |
| [02-data.sql](database/02-data.sql) | 可选的演示数据，包括 3 个社团和 10 项活动 |
| [03-campus-user-profile.sql](database/03-campus-user-profile.sql) | 统一登录后保存模块展示所需的账号 ID、姓名和角色 |

新库按表中顺序执行所需脚本。已有业务库执行第 03 份脚本即可补齐统一登录使用的表。主站核验返回登录名、姓名和角色，其中登录名对应社团业务记录中的人员 ID，受原业务字段长度限制，最多 20 个字符。登录过模块的学生会出现在志愿工时排行榜候选中。

`STUDENT` 可使用学生功能，社团负责人由业务表中的社团关系判定。团委管理员的统一角色为 `TEACHER`，账号还需要与 `M06_ADMIN_LOGIN_NAME` 一致。此配置也用于填写待审记录的审核人。使用已有统一账号时保留上述登录名和角色。演示环境可设置 `@m06_password_hash` 后执行 [演示账号脚本](../sql/provision-demo-accounts-m06.sql)。

## 启动

在 M06 进程中设置以下环境变量。主站认证服务使用独立的 `account` 库。

| 变量 | 用途 |
| --- | --- |
| `DB_URL`、`DB_USERNAME`、`DB_PASSWORD` | M06 业务库连接信息。账号也可以用 `DB_USER` 设置 |
| `AUTH_INTERNAL_SECRET` | 与主站认证服务一致的内部密钥 |
| `AUTH_SERVICE_URL` | 默认 `http://127.0.0.1:18080` |
| `M06_ADMIN_LOGIN_NAME` | 团委管理员统一登录名，默认使用交付包的 `E202500155` |
| `PORT` | 默认 `18006`。修改时同步配置网关的 `M06_PORT` |
| `M06_BIND_ADDRESS` | 默认 `127.0.0.1` |
| `SQL_INIT_MODE` | 默认 `never`，使用已手工初始化的业务库 |

先启动 [校园统一认证服务](../README.md#快速开始)，然后在不同终端从仓库根目录启动 M06 和网关。

```sh
java -jar module06/source/backend/target/m06-backend.jar
node deploy/public-gateway.mjs
```

访问 `http://127.0.0.1:8090/`，登录后选择「社团管理」。模块使用主站 Cookie，退出登录时结束主站会话。

## 单独开发

原有身份选择和演示数据重置功能仅在后端 `standalone` profile 下提供。独立后端默认监听 `8080`。将前端 `.env.example` 复制为 `.env.local` 可让 Vite 开发服务器连接本地后端。

```sh
java -jar module06/source/backend/target/m06-backend.jar --spring.profiles.active=standalone
npm --prefix module06/source/frontend run dev
```

独立模式默认使用本地初始化脚本，已有库可设置 `SQL_INIT_MODE=never`。前端 `npm run build` 生成独立版到 `dist/standalone`。
