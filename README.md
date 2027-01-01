# 随访工作台（FollowUp Desk）— Day 1–2 M0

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

开发调试（需先启动本机后端 8080）：

```powershell
cd frontend
pnpm --filter nurse-web dev     # http://127.0.0.1:5173/
pnpm --filter patient-mobile dev # http://127.0.0.1:5174/m/
```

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

### 本地 Docker Desktop 首次验证步骤

1. 先在 Windows 开始菜单打开 **Docker Desktop**，等右下角/窗口显示 **Engine running**。Docker Desktop 未启动时，`docker` 命令会报错。
2. **新开一个 PowerShell 窗口**，检查：

```powershell
docker version
docker compose version
```

如果提示找不到 `docker`，关闭窗口重新打开；仍不行再检查 Docker Desktop 安装目录是否已加入 PATH。

3. 进入项目根目录：

```powershell
cd C:\Users\hanjp\日常\interview\followup-desk
```

4. 创建本地环境变量文件并修改数据库密码：

```powershell
Copy-Item .env.example .env
notepad .env
```

把 `POSTGRES_PASSWORD=change-me-before-deploy` 改成任意本地密码，例如 `FollowupLocal@2026`。`.env` 已在 `.gitignore` 中，不会被提交。

5. 构建并启动：

```powershell
docker compose up -d --build
```

第一次会拉取 `nginx:stable-alpine`、`postgres:16-alpine`、`eclipse-temurin:21-jre-jammy` 并构建 app 镜像，可能需要几分钟。看到 `Started` / `Running` 即开始成功。

6. 查看状态和日志：

```powershell
docker compose ps
docker compose logs --tail=120 app
```

`ps` 中 `postgres` 应为 healthy，`nginx`、`app` 为 running；`app` 日志应包含 Flyway 迁移成功和 `Demo data reset complete`。

7. 浏览器验证：

- 医护端：`http://localhost:18080/`
- 患者端：`http://localhost:18080/m/`
- 健康检查：`http://localhost:18080/api/v1/health`

8. 停止而不删数据：

```powershell
docker compose down
```

如果想彻底重置本地 Docker 数据卷（会重跑种子）：

```powershell
docker compose down -v
```

注意：

- 本机 Docker Desktop 如果拉镜像很慢，可在 Docker Desktop → Settings → Resources → Proxies 中配置本机代理；本机 Windows 代理是 `127.0.0.1:7897`。
- 不要手动把容器里的 5432 端口映射到宿主机；项目只使用 Nginx 的 18080。
- Docker 启动的 app 使用 `prod,demo`，连接的是 Docker 内的 PostgreSQL 16，不是 Windows 服务的 PostgreSQL 18。

## 演示账号

默认密码为 `Demo@123456`，可用环境变量 `DEMO_PASSWORD` 覆盖。

| 账号 | 角色 | 说明 |
|---|---|---|
| `nurse01` | NURSE | 林晓梅，负责 8 个患者 |
| `nurse02` | NURSE | 周敏，负责 2 个患者，用于越权验证 |
| `admin01` | ADMIN | 系统管理员 |
| `patient01` | PATIENT | 张建国，今日有待办问卷 |

`POST /api/v1/demo/switch-role` 仅存在于 `demo` profile，并由 `DEMO_ROLE_SWITCH_ENABLED` 显式控制。

## 接口

- `GET /api/v1/health`
- `POST /api/v1/auth/staff/login`
- `POST /api/v1/auth/patient/login`
- `POST /api/v1/auth/logout`
- `GET /api/v1/auth/me`
- `GET /api/v1/auth/session`（公开会话探测，始终 200；未登录返回 `authenticated:false`）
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
- Day 2 已补齐 `@followup/shared`、医护端与患者端全部 P0 页面；AI 契约统一为全大写：`priority`（`HIGH / MEDIUM / LOW`）、`suggested_action`（`PHONE_VERIFY / OBSERVE / ESCALATE_TO_DOCTOR`）、`rejectReason` 四值校验。
- `EpisodeListItem` 已补 `diagnosisTag`；`PatientHistoryItem` 与病例详情 `task` 均带 `taskType`、`formSchema`，供共用答案渲染器复用。
- `AuthMeResponse` 拆分 `demoEnabled`（是否激活 `demo` profile）与 `roleSwitchEnabled`（是否允许演示角色切换）。
- `newIdempotencyKey()` 采用 `crypto.randomUUID` → `crypto.getRandomValues` → 时间戳 + `Math.random` 三级兜底，兼容非 HTTPS 公网 HTTP 手机提交。
- 默认使用同源 Session；M0 为简化演示关闭 CSRF，且当前无 HTTPS。只允许虚构数据，不作为生产安全基线。
- `afterCommit + @Async` 尚未提供重启恢复；Day 3 接入真实 AI 时需要补 `ai_status = PENDING` 的补偿扫描。

## 服务器（B 方案）注意事项

- 当前服务器：Ubuntu、约 2GB 内存；**不要在服务器上执行 Maven/Node 构建**，本地构建产物后上传或通过镜像部署。
- 入站只开放 TCP 18080（备用 8088），不要开放 5432、8080、80。
- Docker Hub 直连可能超时。服务器安装 Docker 后需要配置云厂商镜像加速，或从本地 `docker save` 导入 `nginx:stable-alpine`、`postgres:16-alpine`、`eclipse-temurin:21-jre-jammy` 与应用镜像。
- 服务器只运行 `nginx + app + postgres` 三个容器，Compose 已收紧 PostgreSQL 与 JVM 内存参数。

### 服务器离线镜像部署

本地先导出镜像（只需要运行所需的三个镜像，`eclipse-temurin` 仅用于本地构建）：

```powershell
docker save -o followup-desk-images.tar nginx:stable-alpine postgres:16-alpine followup-desk-app:latest
```

把镜像 tar、`docker-compose.server.yml`、`nginx/default.conf`、`.env.example` 和两个前端 `dist` 目录传到服务器后：

```bash
docker load -i followup-desk-images.tar
cd /opt/followup-desk
cp .env.example .env
# 编辑 .env，设置 POSTGRES_PASSWORD
docker compose -f docker-compose.server.yml up -d
docker compose -f docker-compose.server.yml ps
```

服务器方案不包含 `build`，完全依赖已导入的本地镜像。

### Day 2 更新部署（已有服务器环境）

1. 本地重新构建并验证：

```powershell
cd C:\Users\hanjp\日常\interview\followup-desk
docker compose build app
docker compose up -d --force-recreate app nginx
docker save -o followup-desk-images.tar nginx:stable-alpine postgres:16-alpine followup-desk-app:latest
```

2. 将 `followup-desk-images.tar`、`followup-desk-server-bundle.tar.gz` 上传到服务器。

3. 服务器端加载镜像并覆盖静态文件与 Nginx 配置（`.env` 不会被包覆盖）：

```bash
cd /opt/followup-desk
docker load -i followup-desk-images.tar
tar -xzf followup-desk-server-bundle.tar.gz -C /opt/followup-desk
docker compose -f docker-compose.server.yml up -d --force-recreate app nginx
docker compose -f docker-compose.server.yml ps
curl -s http://127.0.0.1:18080/api/v1/health
curl -I http://127.0.0.1:18080/m
```

4. 浏览器打开医护端后点击“重置演示数据”，让新的 AI 样例与种子数据在当前演示库生效；随后验证 `/swagger-ui/index.html` 返回 404、`/m` 相对跳转正常、手机 HTTP 提交正常。
