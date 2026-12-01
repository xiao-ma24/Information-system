<div align="center">

# 校园实验室设备预约与综合管理系统

**Campus Laboratory Equipment Reservation & Integrated Management System**

基于 Spring Boot + Vue 3 的校园实验室综合预约、教学排课、校外租借与日常运维平台

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Java](https://img.shields.io/badge/Java-17-orange)](backend/pom.xml)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-2.7.18-brightgreen)](backend/pom.xml)
[![Vue](https://img.shields.io/badge/Vue-3.5-42b883)](frontend/package.json)
[![Vite](https://img.shields.io/badge/Vite-6.1-646cff)](frontend/package.json)
[![MySQL](https://img.shields.io/badge/MySQL-8-4479a1)](backend/src/main/resources/schema.sql)

</div>

## 门户集成

门户部署使用公共 `lab_mgmt` 中现有的表和数据，帐号由校园门户统一核验。仓库包含源码、建表和迁移脚本。独立运行的演示数据由交付方提供。构建、网关和环境变量见[统一入口部署](../docs/统一入口部署.md#第-09-组实验室管理)。

---

## 📖 项目简介 | Introduction

**中文**：本项目是面向高校实验室管理的**全流程数字化综合平台**，覆盖管理员、教师、学生三类核心角色，整合了**实验室与设备场地管理、普通开放/科研预约、实验教学排课与调课、校外合作租借交接、故障报修与耗材物资运维、信用积分、规则配置与实时消息通知**等完整业务闭环。系统采用前后端分离架构，后端基于 Spring Boot + MyBatis-Plus 提供 RESTful API，前端采用 Vue 3 + Naive UI + Tailwind CSS 构建现代极简精密青绿（Minimalist Light + Precision Teal）视觉风格，支持 JWT 双令牌认证与 WebSocket / SSE 实时通知推送。

---

## ✨ 功能特性 | Features

| 模块 | 说明 |
|------|------|
| 🔐 认证与权限管理 | JWT Access + Refresh 双令牌，Spring Security 角色访问控制（管理员 / 教师 / 学生），支持学生年级与预约资质授权 |
| 🧪 实验室场地管理 | 支持共享（`shared`）、科研（`research`）、教学（`teaching`）分类维护、软硬件配置检索、7日占用日历与临时关闭（`closure`）管控 |
| 🔧 设备与软硬件档案 | 设备台账管理、生命周期状态流转、操作系统/预装软件/硬件规格档案（`equipment_config`）维护 |
| 📅 实验室与设备预约 | 支持设备级时间槽预约与场地级时段预约、学生指导老师关联、实时冲突校验、改期申请与审批、签到/签退 |
| 📚 实验教学排课 | 面向管理员与教师的课程管理、单次实验课排课、1–16 周批量排课预览与冲突检测、课程调课与取消 |
| 🤝 校外合作租借 | 面向共享实验室的校外合作登记、审批、缴费状态跟踪、轮班值班交接与设备归还验收闭环 |
| 🛠️ 日常运维与物资 | 师生故障报修与全链路处理（分诊/维修/验收/操作日志）、设备报废移交、耗材安全库存预警与出入库流水、物资申领与采购单号闭环 |
| ⭐ 信用积分与规则 | 爽约自动扣分、信用等级查询、动态预约规则配置（提前天数、单日时长、信用分门槛等） |
| 🔔 实时通知与看板 | WebSocket + SSE 实时通知中心、订阅偏好设置、ECharts 多维统计仪表盘 |

---

## 🏗️ 技术栈 | Tech Stack

**后端 | Backend**

| 技术 | 版本 |
|------|------|
| Java | 17 |
| Spring Boot | 2.7.18 |
| Spring Security + JWT (JJWT) | 0.12.6 |
| MyBatis-Plus | 3.5.5 |
| MySQL | 8.x |
| SpringDoc OpenAPI (Swagger UI) | 1.8.0 |
| Caffeine Cache / WebSocket / SSE | ✅ |

**前端 | Frontend**

| 技术 | 版本 |
|------|------|
| Vue | 3.5 |
| Vite | 6.1 |
| TypeScript | 5.7 |
| Naive UI | 2.41 |
| Tailwind CSS | 4.0 |
| Pinia + TanStack Vue Query | 2.3 / 5.65 |
| ECharts | 6.0 |

---

## 📁 项目结构 | Project Structure

```text
.
├── backend/                        # Spring Boot 后端
│   ├── src/main/java/com/lab/reservation/
│   │   ├── controller/             # REST 控制器，含 teaching/rental/maintenance 子包
│   │   ├── service/                # 公共业务及 impl；三个业务模块各有对应子包
│   │   ├── entity/                 # 数据实体，含三个业务模块子包
│   │   ├── mapper/                 # MyBatis-Plus 数据访问，含三个业务模块子包
│   │   ├── dto/                    # 请求参数，含三个业务模块子包
│   │   ├── vo/                     # 返回对象，含三个业务模块子包
│   │   ├── security/               # Spring Security + JWT 双令牌认证
│   │   ├── websocket/              # WebSocket / SSE 实时通知
│   │   └── scheduler/              # 定时任务（超时释放、违约巡检等）
│   ├── src/main/resources/
│   │   ├── schema.sql              # 统一数据库建表脚本（27 张业务表）
│   │   ├── data.sql                # 演示初始化数据（含 4 个预设账号与全模块演示数据）
│   │   ├── migrations/             # 增量数据库迁移脚本
│   │   └── application*.yml        # 环境驱动配置文件
│   └── pom.xml
├── frontend/                       # Vue 3 前端（极简浅灰侧栏 + 精密青绿主色）
│   └── src/
│       ├── views/                  # 页面视图（auth/dashboard/lab/equipment/reservation/teaching/rental/maintenance/review/user...）
│       ├── api/                    # API 路径、类型定义与模块封装
│       ├── components/             # 布局与通用业务组件
│       ├── stores/                 # Pinia 状态管理
│       └── composables/            # 组合式函数与权限控制
└── README.md
```

---

## 开发文档

- [共享服务和接口契约](backend/docs/SHARED_API.md)
- [场地 API](VENUE_API.md)
- [教学排课](backend/docs/teaching/README.md)
- [校外租借](backend/docs/rental/README.md)
- [日常运维](backend/docs/maintenance/README.md)

---

## 🚀 快速开始 | Quick Start

### 环境要求 | Prerequisites

| 依赖 | 版本 |
|------|------|
| JDK | 17+ |
| Maven | 3.6+（或使用自带 `mvnw` / `mvnw.cmd`） |
| Node.js | 18+ |
| MySQL | 8.x |

### 1. 初始化数据库 | Initialize Database

```bash
mysql -u root -p < backend/src/main/resources/schema.sql
mysql -u root -p < backend/src/main/resources/data.sql
```

### 2. 启动后端 | Start Backend

```bash
cd backend
# 可通过环境变量覆盖默认数据库凭据（详见 application-dev.yml）
# PowerShell 示例:
# $env:DB_USERNAME="root"; $env:DB_PASSWORD="your_password"
./mvnw spring-boot:run
# Windows PowerShell / CMD:
# .\mvnw.cmd spring-boot:run
```

- API 地址：`http://localhost:8080/api`
- Swagger 文档：`http://localhost:8080/api/swagger-ui.html`

### 3. 启动前端 | Start Frontend

```bash
cd frontend
npm install
npm run dev
```

- 访问地址：`http://localhost:5173`（登录页支持一键填充全部预设演示账号）

---

## 🔑 预设演示账号 | Preset Demo Accounts

> 初始数据由 `backend/src/main/resources/data.sql` 自动导入，**4 个预设演示账号（1 管理员 + 1 教师 + 2 不同年级学生）统一密码均为 `admin123`**（BCrypt 加密存储）。登录页底部亦提供快捷点击填充按钮。

| 角色 | 用户名 | 密码 | 姓名 / 归属部门 | 演示用途说明 |
|------|--------|------|----------------|--------------|
| 管理员 Admin | `admin` | `admin123` | 系统管理员（信息与实验管理中心） | 全局配置、实验室/设备/软件管理、预约审批、校外租借、故障维修与报废移交 |
| 教师 Teacher | `teacher1` | `admin123` | 张教授（计算机科学与技术学院） | 实验教学排课/批量排课、科研与共享实验室预约、故障报修与耗材申购 |
| 大一学生 Student | `student1` | `admin123` | 王同学（大一，无预约资格） | 演示低年级准入限制：可浏览实验室与提交故障报修，暂不可申请实验室预约 |
| 大三学生 Student | `student3` | `admin123` | 李同学（大三，已授权预约资质） | 演示高年级预约闭环：共享实验室预约（含指导老师）、改期申请与故障报修 |

---

## 🧪 测试与构建 | Testing & Build

```bash
# 后端单元测试与集成测试（JUnit 5 + Spring Boot Test）
cd backend && ./mvnw test

# 前端单元测试（Vitest + Vue Test Utils）
cd frontend && npm run test:run

# 前端生产构建与 TypeScript 类型检查
cd frontend && npm run build

# 前端 E2E 测试（Playwright）
cd frontend && npm run test:e2e
```

---

## 🗄️ 数据库表结构概览 | Database Schema (27 Tables)

数据库名：`lab_reservation`（MySQL 8，`utf8mb4`），统一建表脚本见 `backend/src/main/resources/schema.sql`，共 **27 张业务表**：

| 领域 | 数据表 | 说明 |
|------|--------|------|
| 基础与权限 | `sys_user`, `user_review_record`, `user_password_reset_record`, `credit_record` | 用户档案与预约许可、注册审核、密码重置审计、信用积分流水 |
| 实验室与设备 | `lab`, `lab_closure`, `equipment`, `equipment_config`, `equipment_state_record`, `equipment_scrap`, `lab_software`, `lab_software_rel` | 实验室与封闭时段、设备及配置、状态审计、报废单、软件档案与实验室关联 |
| 预约与使用 | `reservation`, `reschedule_request`, `reservation_rule`, `usage_record`, `order_event` | 场地/设备预约主单、改期与调课审批、预约规则、签到使用记录、订单事件流；时间槽按预约计算 |
| 实验教学排课 | `teaching_course`, `teaching_session` | 课程与课次；批次号保存在课次记录中 |
| 校外合作租借 | `external_rental` | 校外租借合同、费用、值班管理员交接与归还记录 |
| 日常运维与物资 | `fault_report`, `fault_action_log`, `consumable_stock`, `consumable_movement`, `material_request` | 故障报修单、维修处理日志、耗材库存、出入库流水、物资申领与采购单 |
| 消息通知 | `notification`, `notification_subscription` | 站内通知消息、用户通知订阅配置 |

---

## ⚙️ 环境变量说明 | Configuration

| 环境变量 | 说明 | 默认值 |
|----------|------|--------|
| `DB_USERNAME` | 数据库用户名 | `root` |
| `DB_PASSWORD` | 数据库密码 | `root123`（本地开发默认） |
| `JWT_SECRET` | JWT 签名密钥（≥256 bit） | 本地开发专用默认值 |
| `SERVER_PORT` | 后端服务端口 | `8080` |
| `CORS_ORIGINS` | 允许跨域访问的前端地址 | `http://localhost:5173` |
| `VITE_BACKEND_PORT` | 前端开发服务器代理的后端端口 | `8080` |

> ⚠️ **生产部署请务必配置独立强密码与随机 `JWT_SECRET`。**

---

## 📜 开源协议 | License

本项目基于 [MIT License](LICENSE) 开源。
