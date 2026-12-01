# module3 · 选课及成绩管理系统统一登录集成

03 组选课及成绩管理系统的 DBA 集成版。新版已通过学生与教师的统一登录验收，云库的上游排课对象仍待接通。部署前核对[交接状态](../docs/DBA接入交接.md)。以下旧版 SQL 仅用于历史环境，先确认表结构再选用。

- 来源：03 组仓库（DBA 克隆） + 本次集成改动
- 状态：**已通过统一登录验收**（学生 / 教师身份、接口矩阵、浏览器走查）
- 认证方式：`CAMPUS_SESSION` → 本组 `authclient` 过滤器核验 → 映射为本地 `CurrentUser`

## 目录

| 路径 | 内容 |
| --- | --- |
| `backend/` | Spring Boot 3.3.5 / Java 17 源码（含 `edu.campus.authclient` 接入组件） |
| `frontend/` | Vue 3 + Vite 源码（构建 base 为 `/m03/`） |
| `sql/01`~`sql/08` | 本组 v9 独立建库脚本 |
| `sql/09_class_schema_compat_views.sql` | 班级统一库兼容视图 |
| `docs/班级统一库兼容说明.md` | 表名映射说明 |
| `deploy/` | 环境变量模板与 Nginx 片段 |

## 快速开始

### 1. 数据库

二选一：

**A. 使用班级统一库（当前方式）**

在 `course_grade_mgmt` 执行兼容视图：

```bash
mysql -h<host> -u<user> -p course_grade_mgmt < sql/09_class_schema_compat_views.sql
```

**B. 使用本组独立库**

```bash
mysql -h<host> -u<user> -p -e "CREATE DATABASE course_grade_v9 CHARACTER SET utf8mb4"
mysql ... course_grade_v9 < sql/01_v6_baseline_12tables.sql
mysql ... course_grade_v9 < sql/02_v6_to_v7.sql
mysql ... course_grade_v9 < sql/03_v7_to_v8.sql
mysql ... course_grade_v9 < sql/04_v8_to_v9.sql
mysql ... course_grade_v9 < sql/06_external_stubs_base.sql
mysql ... course_grade_v9 < sql/07_external_stubs_extra.sql
mysql ... course_grade_v9 < sql/08_seed_demo_data.sql
```

### 2. 前端

```bash
cd frontend
npm ci
npm run build -- --base=/m03/
```

### 3. 后端

```bash
cd backend
mvn -DskipTests package
```

### 4. 启动

```bash
export DB_HOST=<host> DB_PORT=3306 DB_NAME=course_grade_mgmt
export DB_USER=<user> DB_PASS=<password>
export SERVER_PORT=18003
export CAMPUS_AUTH_ENABLED=true
export CAMPUS_AUTH_SERVICE_URL=http://127.0.0.1:18080
export CAMPUS_AUTH_INTERNAL_SECRET='<内部密钥>'
java -jar target/m03-backend.jar --server.address=127.0.0.1 \
  --spring.web.resources.static-locations="file:$(realpath ../frontend/dist)/"
```

健康检查：`GET /api/v1/health`。

## 统一登录改动

| 文件 | 改动 |
| --- | --- |
| `backend/.../edu/campus/authclient/*` | 新增：统一登录核验过滤器（5 个类） |
| `backend/.../common/auth/UnifiedUserBridge.java` | 新增：统一身份 → 本组 `CurrentUser`（学生/教师工号映射） |
| `backend/.../common/auth/AuthInterceptor.java` | 增加统一身份兜底 |
| `backend/.../CourseGradeApplication.java` | `@Import(CampusAuthConfiguration.class)` |
| `frontend/src/router/index.js`、`src/api/request.js` | 登录探测、`/m03/` 子路径 base |
| `frontend/vite.config.js` | `base: '/m03/'` |
| `sql/09_class_schema_compat_views.sql` | 班级统一库兼容视图（28 个） |

## 测试账号

| 账号 | 姓名 | 身份 |
| --- | --- | --- |
| `U202440001` | 张晨曦 | 学生 |
| `U202440002` | 林思远 | 学生 |
| `T000010001` | 王明远 | 教师 |
| `T000010002` | 李晓静 | 教师 |

统一密码 `123456`（账号由认证服务维护）。

学生首次查成绩会返回 `EVAL_REQUIRED`，需先完成评教，这是本组业务规则。

## 验收结果

- 学生成绩接口：学生 200（未评教时 403 + `EVAL_REQUIRED`），教师访问 403
- 教师课堂接口：教师 200，学生 403
- 未登录 / 篡改 Cookie：401
- 浏览器：4 个身份页面显示正确，无 4xx

## 已知限制

1. 班级统一库改列名时，兼容视图需同步更新；长期建议本组代码适配统一 schema；
2. 本组前端构建 base 为 `/m03/`，需部署在统一网关的 `/m03/` 路径下；
3. 一个账号一个角色，同一人跨模块多角色需多个账号。
