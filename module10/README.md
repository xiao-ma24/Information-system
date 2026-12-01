# 10 组科研管理

校园门户的「科研管理」入口为 `/m10/`，提供项目申报、过程与结题办理、成果审核和经费管理。门户版复用 `CAMPUS_SESSION`。后端用统一登录名查找 M10 的账号绑定，再根据业务工号、学院和角色分配权限。

## 构建

使用 JDK 17 和 Maven 3.9，在仓库根目录执行。

```sh
mvn -f module10/source/backend/pom.xml clean verify
```

`module10/source/backend/target/m10-backend.jar` 包含后端、统一认证客户端和科研管理前端。前端使用交付包的静态产物，接入脚本负责预加载统一身份和授权数据，以及转发保存与退出。

已提交适配后的静态资源，Maven 构建可直接使用。需要从同一份原始产物重生成时，用 Node.js 执行 `node module10/tools/adapt-frontend.mjs <原始 index-CCVK1Dns.js> <输出 index-CCVK1Dns.js>`。工具校验交付版本的 SHA-256 和修改位置，新版构建需核对适配点。

## 数据库和账号

生产使用第十组已建好的 MySQL 8 `research_mgmt` 业务库。执行 [portal.sql](database/portal.sql) 添加身份绑定和数据版本两张表，再配置 `m10_campus_identity`。

| 字段 | 用法 |
| --- | --- |
| `login_name` | 与校园统一账号的登录名一致 |
| `employee_id` | 与科研项目、成果和成员中的业务工号一致 |
| `role_code` | `TEACHER`、`COLLEGE_SECRETARY`、`RESEARCH_ADMIN` 或 `TRANSFER_REVIEWER` |
| `college`、`department` | 学院范围和页面展示所需信息 |
| `enabled` | 启用当前绑定 |

科研教师读取本人负责或参与的数据，并提交本人业务。学院科研处读取本学院数据，并进行初审。科研院管理员处理全校科研业务。科转院管理员办理成果复核、认定、查重与入库。保存请求通过版本检查后按记录写入。

独立联调库可依次执行 [demo-schema.sql](database/demo-schema.sql)、[portal.sql](database/portal.sql) 和 [demo-identities.sql](database/demo-identities.sql)。兼容联调脚本按交付后端使用的列提供六张业务表和两张视图。整理完整业务库时采用第十组正式表结构。演示教师账号 `E202600168` 关联种子数据中的业务工号 `20240101`，其余正式绑定按实际人员数据填写。

校园演示库可设置 `@m10_password_hash` 后执行 [演示统一账号脚本](../sql/provision-demo-accounts-m10.sql)。独立空科研库可通过 `M10_SEED_DEMO=true` 载入项目、成果、经费及过程演示数据。

## 启动

| 环境变量 | 配置 |
| --- | --- |
| `DB_URL`、`DB_USER`、`DB_PASSWORD` | M10 科研业务库 |
| `AUTH_INTERNAL_SECRET` | 与主站认证服务一致的内部密钥 |
| `AUTH_SERVICE_URL` | 默认 `http://127.0.0.1:18080` |
| `PORT` | 默认 `18010`，变更时同步设置网关的 `M10_PORT` |
| `M10_BIND_ADDRESS` | 默认 `127.0.0.1` |

先启动 [校园统一认证服务](../README.md#快速开始)，再从仓库根目录在不同终端启动 M10 和网关。

```sh
java -jar module10/source/backend/target/m10-backend.jar
node deploy/public-gateway.mjs
```

访问 `http://127.0.0.1:8090/`，统一登录后点击「科研管理」。

原来的本地演示入口使用 `--spring.profiles.active=standalone` 和独立科研库，默认端口 `8080`。

## 现网部署状态

2026-12-01 已把源码与构建产物放入现有总系统版本目录，由 `campus@m10` 在本机 18010 端口运行，公网由总系统网关提供 `/m10/`。复用现有 `research_mgmt` 业务库，新增 `m10_campus_identity` 和 `m10_state_revision` 接入辅助表，未导入演示数据或新建统一账号。仅按本目录文档为现有教师 `E202600168` 配置业务工号 `20240101` 的身份绑定。

已验证总系统登录、10 组入口、身份接口和科研数据读取均返回 200；原有 03、06、14、15 组入口在网关切换后仍返回 200。其他科研岗位的账号绑定、业务表单和数据范围由 10 组继续人工验收。
