# 随访工作台（FollowUp Desk）— Day 1 M0

智能随访系统试题三的 Day 1 垂直切片：Spring Boot + PostgreSQL + Vue 3 + Nginx。

当前实现范围以父目录中的《Day1-需求与技术规格说明书.md》为准。M0 只做可在 3 天内验证的主闭环，不调用真实 AI。

## 目录

```text
backend/                 Spring Boot 3.5.x / Java 21 / MyBatis-Plus / Flyway
frontend/                pnpm Monorepo
  apps/nurse-web/        医护端空壳，Vite base = /
  apps/patient-mobile/   患者端空壳，Vite base = /m/
nginx/default.conf       静态托管 + /api/v1 反代
docker-compose.yml       nginx + app + postgres
```

## 本地前置

- JDK 21（本机已安装 `C:\Program Files\Java\jdk-21.0.12.1`，默认 Java 可能仍是 8，构建前请显式切换）
- Maven 3.9+
- Node.js 20+ 与 pnpm 9.15.4
- 本地 PostgreSQL 16
- 可选：本地 Docker Desktop，用于验证 Compose

### 本地数据库

```sql
CREATE ROLE followup LOGIN PASSWORD 'followup';
CREATE DATABASE followup OWNER followup;
```

默认连接为 `jdbc:postgresql://localhost:5432/followup`，用户/密码为 `followup/followup`，可通过环境变量覆盖 Spring 数据源配置。

## 启动

### 后端

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.12.1'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=prod,demo
```

首次启动时 Flyway 建表；`demo` profile 在没有医护账号时会自动生成演示数据。

本机 Maven 默认仓库目录如遇权限问题，可使用项目内临时仓库配置（不提交到 Git）：

```powershell
mvn -s ..\.m2repo\settings.xml spring-boot:run -Dspring-boot.run.profiles=prod,demo
```

### 前端

```powershell
cd frontend
pnpm install
pnpm build:nurse
pnpm build:patient
```

产物在：
- `frontend/apps/nurse-web/dist`
- `frontend/apps/patient-mobile/dist`

### Docker Compose

启动前先生成两个产物：

```powershell
cd backend
mvn -DskipTests package
cd ..\frontend
pnpm build
cd ..
Copy-Item .env.example .env
# 编辑 .env，至少替换 POSTGRES_PASSWORD
docker compose up -d --build
```

访问：
- 医护端：`http://<服务器IP>:18080/`
- 患者端：`http://<服务器IP>:18080/m/`
- 健康检查：`http://<服务器IP>:18080/api/v1/health`

## 演示账号

默认密码为 `Demo@123456`，可用环境变量 `DEMO_PASSWORD` 覆盖。

| 账号 | 角色 | 说明 |
|---|---|---|
| `nurse01` | NURSE | 林晓梅，负责 8 个患者 |
| `nurse02` | NURSE | 周敏，负责 2 个患者，用于越权验证 |
| `admin01` | ADMIN | 系统管理员 |
| `patient01` | PATIENT | 张建国，今日有待办问卷 |

`POST /api/v1/demo/switch-role` 仅存在于 `demo` profile，并由 `DEMO_ROLE_SWITCH_ENABLED` 显式控制。

## Day 1 接口

- `GET /api/v1/health`
- `POST /api/v1/auth/staff/login`
- `POST /api/v1/auth/patient/login`
- `POST /api/v1/auth/logout`
- `GET /api/v1/auth/me`
- `POST /api/v1/demo/switch-role`（demo）
- `POST /api/v1/demo/reset`（demo，已登录医护）
- `POST /api/v1/staff/plans`
- `GET /api/v1/staff/dashboard`
- `GET /api/v1/staff/episodes`
- `GET /api/v1/staff/episodes/{episodeId}`
- `GET /api/v1/staff/cases/{caseId}`
- `POST /api/v1/staff/cases/{caseId}/handle`
- `POST /api/v1/staff/cases/{caseId}/review-ai`
- `GET /api/v1/patient/today`
- `GET /api/v1/patient/history`
- `POST /api/v1/patient/tasks/{taskId}/submit`

OpenAPI：`/v3/api-docs`，Swagger UI：`/swagger-ui.html`（当前只用于开发验证；正式暴露前应限制访问）。

## 当前实现说明

- 13 张表与关键索引在 `backend/src/main/resources/db/migration/V1__init.sql`。
- 5 条确定性规则在 `DeterministicRuleEvaluator`，规则命中后写 `followup_case`，`ai_review_status = NONE`。
- 患者提交时抽取 `TEMP / BP_SYS / BP_DIA / WEIGHT / PAIN_SCORE` 到 `patient_observation`。
- Day 1 真实 AI 调用未实现；提交事务后调用 `AsyncAiDispatcher` 占位实现，只写日志。
- 演示种子中的“赵国庆”带预置 AI 样例，明确标记 `"demoSample": true`；它用于 Day 1 `review-ai` 接口验证，不是真实模型产出。
- 默认使用同源 Session；M0 为简化演示关闭 CSRF，且当前无 HTTPS。只允许虚构数据，不作为生产安全基线。
- `afterCommit + @Async` 尚未提供重启恢复；Day 3 接入真实 AI 时需要补 `ai_status = PENDING` 的补偿扫描。

## 服务器（B 方案）注意事项

- 当前服务器：Ubuntu、约 2GB 内存；**不要在服务器上执行 Maven/Node 构建**，本地构建产物后上传或通过镜像部署。
- 入站只开放 TCP 18080（备用 8088），不要开放 5432、8080、80。
- Docker Hub 直连可能超时。服务器安装 Docker 后需要配置云厂商镜像加速，或从本地 `docker save` 导入 `nginx:stable-alpine`、`postgres:16-alpine`、`eclipse-temurin:21-jre-jammy` 与应用镜像。
- 服务器只运行 `nginx + app + postgres` 三个容器，Compose 已收紧 PostgreSQL 与 JVM 内存参数。
