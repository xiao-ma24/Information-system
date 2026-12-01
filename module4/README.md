# 第四组师资管理运行库接入说明

向班级部署人员交付的升级包是 `release/m04-finance-payroll-20261130.zip`。

师资后端连接班级 `faculty_mgmt` 读取 8 张核心表，启动后执行首次同步，然后每 5 分钟读取一次。同步记录和审批办理结果保存在第四组的独立运行库 `faculty_runtime`。人事可从“云端资料”点击“立即同步”，并查看最近成功同步时间。

“云端资料”可查看机构、人员档案、账号、请销假、培训、出国境、考核和异动。人员档案、机构名称以及办事页面使用的机构选项会读取本地合并结果。云库的业务记录原值可从各业务页面的“查看云端记录”进入查询。云端 8 张表没有审批历史、附件和版本字段，因此系统内的办理状态通过原有审批流程更新。账号和资料按本地人员权限展示。

人员和机构按编号合并。初次同步时，两边同一字段已有不同值的列会列入“待核对”。之后只有云端改动且本地值仍等于上一次云端值时，修改才会进入本地档案。本地和云端都改过的列需由人事核对。云端删除的资料会从普通云端查询中移除，并在“待核对”里保留记录。本地历史仍可查阅。未登记名称和考核类别的岗位显示原始代码，可在档案中查询，需补充考核分类后再纳入新考核。

新增云端账号会形成停用的本地账号资料。启用账号和审批授权沿用本地管理规则，云端密码摘要不会导入。已有子系统账号仍使用其原密码。同步失败时页面显示最近一次成功获取的资料及失败状态。

## 财务应发工资

后端在同一个只读事务里通过 `emp_id` 关联 `faculty_mgmt.t_employee` 和 `finance_mgmt.fin_payroll`。工资采用财务的 `gross_pay`。每位人员取当前月份及以前最新一条，依次按工资月份、发放日期及批次号降序排序。同月多批时展示排在最前的一条应发合计。财务发放状态随财务记录管理，此查询不以发放状态作为应发工资的筛选条件。

匹配结果同步到独立运行库，`faculty_runtime.v_employee_salary` 通过工号关联人员并把应发工资和工资月份分别提供给 `salary`、`salary_period`。教职工在“我的档案”可查看本人应发工资，人事在授权范围内可从“人员档案”和“云端资料”查看。没有匹配工资时，“我的档案”和档案详情显示“待财务提供”。财务读取失败时保留上次结果并标示失败，师资资料仍可同步。工资接入启用时，数据交换停止接收模拟工资。

## 部署文件

| 文件 | 用途 |
| --- | --- |
| `m04-backend.jar` | 第四组可执行后端，运行环境为 Java 21 |
| `database/cloud-sync-schema.sql` | 在现有独立运行库补齐同步表及岗位代码约束 |
| `database/finance-payroll-schema.sql` | 在独立运行库创建工资同步表和按工号关联的工资视图 |
| `config/cloud-runtime.env.example` | 后端服务的环境变量示例 |
| `source/` | 前后端源码、Maven Wrapper 和构建配置 |
| `frontend-dist/` | 与 JAR 内置页面对应的前端构建结果 |
| `docs/` | 登录认证及角色权限说明 |
| `verification/` | 数据核对与后端测试结果 |
| `SHA256SUMS` | 包内文件的校验值 |

## 在总系统中切换第四组后端

1. 在第四组独立 MySQL 实例的 `faculty_runtime` 依次执行 `database/cloud-sync-schema.sql` 和 `database/finance-payroll-schema.sql`。如果尚未部署独立运行库，先用 11 月 30 日的初次部署包 `m04-cloud-runtime-20261130.zip` 初始化该库和附件。由运行库管理员执行升级脚本，目标库为 `faculty_runtime`。
2. 为第四组服务配置 `FACULTY_RUNTIME_DB_URL`、`FACULTY_RUNTIME_DB_USER`、`FACULTY_RUNTIME_DB_PASSWORD`，沿用独立库、附件持久目录及身份密钥。运行库账号需要当前库的 SELECT、INSERT、UPDATE、DELETE 权限。
3. 配置 `FACULTY_SOURCE_DB_URL`、`FACULTY_SOURCE_DB_USER`、`FACULTY_SOURCE_DB_PASSWORD`。JDBC 地址由 DBA 提供，末尾库名为 `faculty_mgmt`。源库账号需要师资核心表的 SELECT 权限，以及同实例上 `finance_mgmt.fin_payroll` 的 `emp_id`、`gross_pay`、`pay_month`、`pay_date`、`batch_no` 字段 SELECT 权限。源库和运行库密码分别通过部署环境注入。定时同步间隔可用 `FACULTY_CLOUD_SYNC_INTERVAL_MS` 调整，单位为毫秒。连接参数按 DBA 提供的 TLS 配置设置。`cloud-runtime` 配置默认开启财务接入，可用 `FACULTY_FINANCE_PAYROLL_ENABLED=false` 在仅需师资同步的环境关闭。
4. 用本包的 JAR 启动第四组后端，启用 `cloud-runtime` 配置，并沿用总系统当前的端口和路由。若班级集成代码里已经增加了认证或网关适配，由集成人员从 `source/` 合入本次源码，再构建部署。

   ```bash
   java -Duser.timezone=Asia/Shanghai -jar m04-backend.jar --spring.profiles.active=cloud-runtime
   ```

5. 检查 `/api/v1/health`，再通过总系统进入“云端资料”。看到最近成功同步时间后，按 8 张表对照 DMS 记录数。在“人员档案”输入新增工号核对显示。用在两套名册中都存在的工号核对档案的“最近月度应发工资”和“工资期间”，并检查原有待办按权限查询。

启动时检查 `faculty_runtime` 及所需表。Flyway、演示账号和样本自动初始化保持关闭。到期提醒及异动调度仍由 `FACULTY_JOBS_ENABLED` 控制。

## 重新构建

前端使用 Node.js 22.12 或更高版本。后端使用 Java 21 和 Spring Boot 3.5.16。

1. 进入 `source/frontend`，运行 `npm ci` 和 `npm run build`。
2. 进入 `source/backend`，在 Linux 上运行 `sh mvnw --batch-mode --no-transfer-progress clean package`，在 Windows 上运行 `.\mvnw.cmd --batch-mode --no-transfer-progress clean package`。构建会将前端页面编入 `target/faculty-management-0.1.0.jar`。
3. 将构建结果作为第四组的 `m04-backend.jar` 部署。

原项目的 `scripts/prepare-cloud-runtime.mjs` 用于首次迁移时核对旧数据及附件。第四组后端启动后会自动执行后续同步。
