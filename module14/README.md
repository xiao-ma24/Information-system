# 14 组后勤管理

校园门户的「后勤管理」入口是 `/m14/`。网关把页面、接口和附件请求转发到 M14 的 Spring Boot 服务，Vue 路由在模块内刷新时仍可打开。

## 2026-12-02 附件预览更新

公告正文和投诉证据通过 `/m14/api/files/content` 预览。接口校验登录，支持历史 `/uploads/` 和 `/files/` 附件链接，并从 `M14_UPLOAD_DIR` 读取文件。发布时使用已有的数据库和附件存储目录。

## 2026-12-01 更新

- 个人车证登记时检查单位车辆台账，教职工车辆列表排除已作废车证。
- 临时停车离场时生成计时账单，实际缴费完成后放行。开启 `PARKING_DEMO_PAYMENT=true` 的课程演示环境支持出口模拟结算。
- 每笔退费使用独立流水号，缴费与退费按同一账单串行处理。
- 申领审批和核对候选包含具备对应岗位的部门管理员。

仓库的演示脚本用于创建独立联调库。正式人员切换、学籍同步、车证归属修正和新版种子数据使用 2026-12-01 交付包里的 `db/` 文件，由数据库维护人按目标库的已有数据和迁移顺序执行。门户身份仍由校园认证服务签发，后勤角色和数据范围读取 `lg_person`。

## 构建

在仓库根目录使用 JDK 17、Maven 3.9、Node.js 18+ 和 npm。

```sh
npm --prefix module14/source/frontend ci
npm --prefix module14/source/frontend run build:campus
mvn -f module14/source/backend/pom.xml clean package
```

可执行文件位于 `module14/source/backend/target/m14-backend.jar`，其中已包含 `/m14/` 版前端和仓库的 `authclient`。

## 数据库和统一账号

使用 MySQL 8 的 `logistics_mgmt` 库。新建演示库时，从仓库根目录执行以下命令。

```sh
mysql --default-character-set=utf8mb4 -u <user> -p -e "CREATE DATABASE logistics_mgmt CHARACTER SET utf8mb4"
mysql --default-character-set=utf8mb4 -u <user> -p logistics_mgmt -e "source module14/database/init-demo.sql"
```

`init-demo.sql` 依次建表并导入种子与补丁，其中包含清理演示停车数据的操作。新库的 `schema.sql` 已包含 `lg_vehicle_schedule.reject_reason`。旧库缺少此列时可执行 `patch_20261130_commute_reject_reason.sql`。其他补丁按旧库的实际结构和数据选择。附件预览需要磁盘上有 `lg_file_index` 指向的文件。原交付的种子只包含样例附件索引。

统一账号的 `login_name` 对应 `lg_person.person_code`。后勤角色、部门、岗位及本地人员 ID 由后勤人员记录解析。未关联有效人员的统一账号会收到 403。新建演示账号时，可按 `lg_person` 中的 `20240101`（学生）、`T2020001`（教职工）、`1002`（维修工）和 `1001`（办公室）配置统一账号。两个库在同一 MySQL 实例时，可先设置 `@m14_person_code` 与 `@m14_password_hash`，再执行 [单账号开通脚本](../sql/provision-account-m14.sql)。已有同名账号保持其当前配置。

## 启动和入口

| M14 配置 | 取值 |
| --- | --- |
| `DB_URL`、`DB_USER`、`DB_PASSWORD` | M14 业务库连接参数 |
| `AUTH_INTERNAL_SECRET` | 与统一认证服务一致的内部密钥 |
| `AUTH_SERVICE_URL` | 默认 `http://127.0.0.1:18080` |
| `PORT` | 默认 `18014`。改端口时同步设置网关的 `M14_PORT` |
| `M14_UPLOAD_DIR` | 附件存储目录，默认启动目录下的 `uploads/` |
| `M14_BIND_ADDRESS` | 默认 `127.0.0.1` |

可用环境变量配置 M14，也可把 [db.env.example](source/backend/db.env.example) 复制为启动目录下的 `db.env` 并填写连接信息。主站认证使用自己的 `account` 库。

先启动 [统一认证服务](../README.md#快速开始)，再在其他终端分别启动 M14 和仓库网关。

```sh
java -jar module14/source/backend/target/m14-backend.jar
node deploy/public-gateway.mjs
```

打开 `http://127.0.0.1:8090/`，统一登录后点击「后勤管理」。M14 通过 `CAMPUS_SESSION` 核验会话，退出时调用主站的退出接口。网关与各组的同源部署约定见 [统一入口部署](../docs/统一入口部署.md)。

## 演示扫码支付

在课程演示实例中，为 M14 服务设置 `PARKING_DEMO_PAYMENT=true` 后重启。也可以把 [演示支付配置](config/demo-payment.properties) 合入后端进程工作目录下的 `config/application.properties`，再重启服务。使用仓库的启动脚本时，M14 的工作目录为 `/srv/campus/data/m14`。

通过校园门户进入「我的账单」，用演示账单验证模拟扫码支付。成功提交会更新对应账单的缴费状态，并登记模拟支付流水。恢复默认关闭时，移除启用配置并重启 M14。

## 单独开发

后端使用 `standalone` Spring profile 和同一套 M14 数据库配置，默认监听端口 `8081`。前端通过 Vite 开发代理调用后端。

```sh
mvn -f module14/source/backend/pom.xml spring-boot:run -Dspring-boot.run.profiles=standalone
npm --prefix module14/source/frontend run dev
```

访问 `http://localhost:5173/` 使用 M14 本地演示登录。`npm --prefix module14/source/frontend run build` 生成独立前端到 `dist/standalone`。
