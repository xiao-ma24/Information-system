# 12 组校医院管理

校园门户「校医院管理」使用 `/m12/`。现网点击入口后由 12 组自己的登录页认证，不需要与校园统一账号建立对应关系。患者进入 `/m12/student`，医务员工进入 `/m12/staff`。Spring Boot JAR 提供前端资源和接口，服务端监听 `127.0.0.1:18012`。

2026-12-01 更新。独立登录接受已关联的学号、工号和身份证号。列表按响应批量查询业务编号，后续请求可以读取新提交的编号。

## 构建和运行

在仓库根目录使用 JDK 17、Maven 3.9、Node.js 24 和 npm。

```sh
npm --prefix module12/source/frontend ci
npm --prefix module12/source/frontend run build:embedded
mvn -f module12/source/backend/pom.xml -DskipTests clean package
```

参照 [db.env.example](db.env.example) 为校医院进程设置环境变量。使用 `DB_URL`、`DB_USER` 和 `DB_PASSWORD` 连接现有校医院库。独立登录模式不需要 `AUTH_INTERNAL_SECRET`。

```sh
java -jar module12/source/backend/target/m12-backend.jar
node deploy/public-gateway.mjs
```

访问 `http://127.0.0.1:8090/` 登录后进入校医院。变更服务端口时，同步设置网关的 `M12_PORT`。网关将 `/m12/api/` 转发到服务的 `/api/`，`/m12/api/events` 使用 SSE。

## 校园账号映射（仅统一登录模式使用）

- 若以后改回 `campus` profile，统一会话由 `CAMPUS_SESSION` 核验。优先使用 `hos_portal_account.unified_login` 匹配校园登录名。
- 对未设置统一登录名的本组账号，用校园 `business_id` 匹配 `hos_portal_account.business_id`，或患者的学号、工号及员工岗位的工号。已填写的关联编号须与统一账号一致。
- 患者需关联现有校医院档案。员工需在 `hos_staff_role` 中有有效岗位，权限来自该岗位与 `hos_staff_permission`。未关联、已停用或存在歧义的账号会收到 403。退出由校园门户处理。

## 数据库

现有环境使用交付包对应的 MySQL 8 `campus_clinic_mgmt` 库。启动不初始化数据库，处方编码补齐可在核对库后单独启用 `CLINIC_PRESCRIPTION_BACKFILL=true`。患者登录读取已有档案。

[database/schema.sql](database/schema.sql) 提供空库建表结构，包含对 `student_status_mgmt.student` 和 `faculty_mgmt.t_employee` 的外键。建测试库时可先准备符合定义的上游键表。门户运行不依赖交付包内的云库凭据或生产数据文件。

## 独立调试

用测试库环境变量启动默认 Spring 配置，后端监听 8080。执行 `npm --prefix module12/source/frontend run dev`，Vite 将本地 `/api/` 代理到后端。独立构建使用 `npm --prefix module12/source/frontend run build`，从包含 `dist/` 的目录启动 JAR 可使用本组独立登录。
