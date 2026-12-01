# 校园信息系统 · 统一认证与门户

DBA 侧代码仓库：统一认证服务、登录页与模块门户、各组接入组件，以及接口规范和组间约定文档。

## 目录

| 路径 | 内容 |
| --- | --- |
| `backend/` | 统一认证服务（Spring Boot 3.4 + MySQL，Java 17） |
| `web/` | 北科新闻首页、登录页与模块门户，构建时打包进认证服务的静态目录 |
| `client/` | 提供给各业务组的接入组件（`edu.campus.authclient`） |
| `接口规范_v1.md` | 认证服务对外接口、Cookie、核验接口与状态码约定 |
| `给各组的接入通知.md` | 发给 15 个组的接入建议与交付要求 |
| `docs/DBA工作梳理.md` | 整体方案、分工与部署安排 |

## 快速开始

```bash
# 1. 建表（在 account 库执行一次）
mysql -h <地址> -P 3306 -u <账号> -p account < backend/schema.sql

# 2. 启动认证服务（默认 18080）
export DB_URL='jdbc:mysql://<地址>:3306/account?allowPublicKeyRetrieval=true'
export DB_USER='<账号>'
export DB_PASSWORD='<密码>'
export AUTH_INTERNAL_SECRET='<与各组约定的密钥>'
cd backend && mvn spring-boot:run
```

启动后访问 `http://127.0.0.1:18080/` 是北科新闻首页；点击“融合门户”进入业务系统，未登录时跳转 `/login.html`，登录成功进入 `/portal.html`。

新闻首页固定展示 2026 年 11 月 26 日截图中的 4 条头条和 8 条要闻，新闻和“查看更多”在新标签页打开官网。校徽、银杏装饰、图片与图标字体放在 `web/assets/ustb/`，首页展示不依赖官网接口。页面接入和素材出处见 [北科新闻首页](docs/北科新闻首页.md)。

本地没有 MySQL 时可用内存库跑通流程：

```bash
cd backend && mvn spring-boot:run -Dspring-boot.run.profiles=h2
```

H2 模式会自动建表并写入三个演示账号（`stu01` / `teacher01` / `staff01`，密码 `campus123`）。

## 账号

账号统一存放在 `account` 库的 `account` 表：登录名、BCrypt 密码哈希、身份、业务编号。一个身份一个账号，登录时不需要选择身份。

学生账号已从 `student_status_mgmt.student` 导入，脚本见 `backend/seed-student-accounts.sql`，初始密码 `123456`。

## 接入方式

见 [client/README.md](./client/README.md)：复制 `authclient` 包 → 启动类加 `@Import` → 配置 `service-url` 与 `internal-secret` → 业务代码用 `CampusUserContext.get()` 取当前用户。

## 部署

同源反向代理把 `/api/auth/` 转发到认证服务，`/modules/m01/` 与 `/api/m01/` 转发到各组服务。正式环境启用 HTTPS，并设置 `COOKIE_SECURE=true`。

## 分组接入

- [05 组财务管理](module05/README.md) 使用统一门户的 `/m05/` 入口。
- [13 组研究生管理](module13/README.md) 使用统一门户的 `/m13/` 入口。
- [14 组后勤管理](module14/README.md) 使用统一门户的 `/m14/` 入口。
- [分组接入手册](docs/分组接入手册.md)：接入套路、高发问题、验收标准
- 已接入模块仓库：
  - [module3](https://github.com/xiao-ma24/module3)：03 组选课及成绩
  - [module4](https://github.com/xiao-ma24/module4)：04 组师资管理
  - [module8](https://github.com/xiao-ma24/module8)：08 组物资管理
