# 第四组师资管理班级接入说明

本组模块可在 Java 21 环境运行。前端为 Vue 3 和 Vite，后端为 Spring Boot 3.5.16，使用 JDBC 和 Flyway 管理本组 MySQL 表。当前班级适配已完成本地验证，尚未连接课程 RDS，统一认证组件和真实跨组交换仍待联调。

## 交付内容

`release/m04-integration-20261127.zip` 解压后包含以下内容。

| 路径 | 用途 |
|---|---|
| `m04-backend.jar` | 按第四组命名的可执行 JAR，已包含本组前端静态页面 |
| `frontend-dist/` | 可单独部署的前端构建结果 |
| `source/backend/` | 后端源码、Maven Wrapper、配置和迁移 SQL |
| `source/frontend/` | 前端源码、锁文件及构建命令 |
| `database/migrations/` | V1 至 V6 数据库迁移脚本，执行前由 DBA 核对已有表 |
| `config/` | PowerShell 和 Bash 环境变量示例，不含密码和密钥 |
| `docs/authentication.md` | 登录文件、当前用户、Cookie、401 和后续认证替换点 |
| `docs/roles-and-permissions.md` | 各身份可办理的业务及数据范围 |
| `verification/` | 既有业务验收、Windows 验收、本次班级配置验收 |
| `SHA256SUMS` | 包内文件校验值 |

本包不包含数据库密码、身份加密密钥、现有数据库备份或附件。它是集成程序包，现有本地数据不会因打包被移动或删除。若需要将当前演示记录迁入云端，应另行执行数据库与附件一致性备份，并私下交接原加密及检索密钥。

## 运行环境与构建

| 项目 | 要求 |
|---|---|
| JDK / JRE | Java 21；当前 JAR 不能在 Java 17 上运行，应向 DBA 说明 |
| Spring Boot | 3.5.16 |
| Node.js | 22.12 或更高，仅构建前端需要 |
| 数据库 | 本地已验收 MySQL 8.4.10；教程所述云端 MySQL 8.0.36 尚未实测 |
| 端口 | `class` 配置读取 `PORT`，兼容 `FACULTY_PORT`，默认18080 |
| 数据库连接池 | 默认最多3个连接，最少保留1个空闲连接 |

解压交付包后，先进入 `source/frontend`，执行：

```powershell
npm ci
npm run build
```

再进入 `source/backend`，确认 `JAVA_HOME` 指向 JDK 21，执行：

```powershell
.\mvnw.cmd --batch-mode --no-transfer-progress clean package
```

后端构建会把相邻 `frontend/dist` 编入 JAR。构建结果是 `target/faculty-management-0.1.0.jar`，交给 DBA 时复制命名为 `m04-backend.jar`。Linux 使用 `sh mvnw --batch-mode --no-transfer-progress clean package`。前端开发时可使用 `npm run dev`，当前 Vite 代理目标是本机18080；变更后端开发端口时同步修改代理。

在原工程根目录执行 `powershell -NoProfile -File scripts/package-class.ps1`，可重新构建和生成整套交付包。Windows 便携包仍用于离线演示，不作为本次集成包。

## 班级 RDS 连接配置

教程为第四组分配的数据库名称是 `faculty_mgmt`。地址与连接参数在 `config/environment.example.ps1` 或 `config/environment.example.sh` 中。地址来源于课程教程，实际连接权限和账号由 DBA 提供。

| 环境变量 | 配置内容 |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `class`，启用班级配置 |
| `DB_URL` | 教程 RDS 地址，库名使用 `faculty_mgmt` |
| `DB_USER`、`DB_PASSWORD` | DBA 单独分配，不能写入源码或交付包 |
| `PORT` | DBA 分配的监听端口 |
| `SERVER_ADDRESS` | 默认 `127.0.0.1`；容器或其他主机需直连时按部署拓扑设置 `0.0.0.0` |
| `FACULTY_IDENTITY_KEY` | 原身份加密密钥，Base64编码32字节 |
| `FACULTY_LOOKUP_KEY` | 原检索密钥，Base64编码32字节，须与加密密钥不同 |
| `FACULTY_STORAGE` | 持久化附件目录；迁移旧数据时恢复对应附件 |
| `FACULTY_SECURE_COOKIE` | 浏览器使用 HTTPS 时设置 `true` |
| `FACULTY_MIGRATE` | 默认 `false`，DBA 核对数据库及备份后才可启用 Flyway |
| `FACULTY_SEED_ENABLED` | 默认 `false`，不自动初始化演示账号和样本 |
| `FACULTY_JOBS_ENABLED` | 默认 `false`，联调确认后再启用到期提醒和人员异动调度 |

`class` 配置优先读取教程变量 `DB_*` 和 `PORT`；普通本地配置优先使用既有的 `FACULTY_*` 变量。不要同时配置两套不同地址。若 DBA 给出现成配置，Spring Boot 的 `SPRING_DATASOURCE_*`、`SERVER_PORT` 等标准环境变量也可覆盖配置。

在交付包根目录中注入上述私有配置后启动：

```powershell
java -Duser.timezone=Asia/Shanghai -jar .\m04-backend.jar --spring.profiles.active=class
```

Linux 对应 `java -Duser.timezone=Asia/Shanghai -jar ./m04-backend.jar --spring.profiles.active=class`。本机开发仍使用原来的 `start-local.cmd` 或 `node scripts/local.mjs start`；这些脚本会启动并连接本机 MySQL，不用于连接课程 RDS。

## 数据库接入顺序

1. DBA 提供第四组账号后，先只读检查 `SELECT VERSION()`、`SELECT DATABASE()`、`SHOW TABLES`、表结构和权限，确认连接的是 `faculty_mgmt`。
2. 教程记载云库已有1张表，应比较表名、字段、约束及现有数据。不能仅因库中有表就开启 Flyway baseline；也不能直接执行 V1 覆盖已有同名表。
3. 选择迁移路径。迁入当前系统数据时，使用包含 Flyway 履历的本组一致性备份、原密钥和附件；创建新环境时，由 DBA 确认全部 V1—V6 迁移和基础数据初始化安排。SQL中的角色和课程字典为本组原型数据。
4. 核对已具备27张业务表、V6字段、外键、字典、账号及授权。`class` 启动只读检查所需表是否存在，缺少时明确报错退出；这项检查不代替字段级结构比对。
5. 正常启动后访问 `http://服务器地址:端口/api/v1/health`，返回 `UP` 才表示健康接口数据库检查成功。浏览器访问同地址的 `/#/` 进入本组工作台。
6. 使用已导入的工号进行登录和审批测试，验证附件、工资字段可见性、学院范围、培训出国联动和考核，再按需要启用定时任务。

该配置默认关闭自动迁移、演示初始化和定时任务。直接用一个空库启动将报告缺少业务表，不会自动创建27张表或写入人员数据。首次初始化确有需要时由部署人员设置 `FACULTY_MIGRATE=true`、`FACULTY_SEED_ENABLED=true` 并提供 `FACULTY_DEMO_PASSWORD`；它会写入基础机构、字典及10名虚构演示人员，不能在未经核对的共享库上使用。157人课程样本不会在 `class` 配置下自动导入。

教程说明目前 RDS 未启用 SSL，示例暂用 `sslMode=DISABLED` 和 `allowPublicKeyRetrieval=true`。DBA 启用 SSL 后应按其证书要求调整，不要自行假设服务器已开启 TLS。

连接示例以编码后的 `+08:00` 设置中国标准时间，与业务的 `Asia/Shanghai` 时区一致，避免数据库尚未导入命名时区表时出现 `Unknown or incorrect time zone`。

## 页面部署与统一认证

模块入口是页面地址，例如 `https://本组模块域名/#/`，不需要启动接口或在跳转URL中传递工号、角色、令牌。当前构建使用根路径 `/assets/` 与 `/api/v1/`；优先由 DBA 为模块安排独立站点或明确的同源代理。若统一采用 `/m04/` 子路径部署，还需一起确认静态资源 base、API前缀及反向代理重写，当前包未宣称已适配该路径。

当前运行的是本组工号登录，Cookie 为 `FACULTY_SESSION`。统一认证 Cookie 和本组会话不等价；待 DBA 提供核验组件后，将认证主体映射成本组 `emp_id`，保留本地角色与机构授权校验，并联调登录失效、退出、CSRF 和重复登录场景。不要直接信任前端URL或可伪造请求头中的角色信息。具体文件及替换点见 `docs/authentication.md`。

工资、教学科研来源、外事批件和其他组接收回执仍采用课程模拟，真实跨组调用由对应小组另外约定接口与权限；数据库连通不代表这些业务已经对接。
