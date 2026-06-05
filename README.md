# AI Agent 智能客服

Spring Boot 3.2 + 通义千问 + RAG 知识库 + Agent Tools + Redis 会话 + RabbitMQ 工单。

## 快速启动

### 1. 配置环境变量

```bash
# 复制模板并编辑（填入 DashScope / 可选 DashVector 密钥）
copy .env.example .env          # Windows
cp .env.example .env            # Linux / macOS
```

| 变量 | 必填 | 说明 |
|------|------|------|
| `DASHSCOPE_API_KEY` | 是 | [灵积控制台](https://dashscope.console.aliyun.com/apiKey) — LLM + Embedding |
| `DASHVECTOR_API_KEY` | 否 | [DashVector 控制台](https://dashvector.console.aliyun.com/) → API-KEY 管理 |
| `DASHVECTOR_ENDPOINT` | 否 | Cluster 详情 → Cluster Endpoint |
| `JWT_SECRET` | 生产必填 | ≥32 字符，本地可用默认值 |

未配置 DashVector 时自动 **纯关键词检索**，不影响启动。

### 2. 启动后端

```powershell
# Windows（PowerShell，项目根目录）
.\scripts\start-backend.ps1
```

```bash
# Linux / macOS
chmod +x scripts/start-backend.sh
./scripts/start-backend.sh
```

或手动加载后启动：

```bash
export DASHSCOPE_API_KEY=sk-xxx
export DASHVECTOR_API_KEY=xxx
export DASHVECTOR_ENDPOINT=vrs-cn-xxxxx.dashvector.cn-hangzhou.aliyuncs.com
mvn spring-boot:run
```

### 3. 启动前端

```powershell
.\scripts\start-frontend.ps1    # Windows
./scripts/start-frontend.sh     # Linux
```

### 认证（JWT）

```http
POST /api/auth/login
Content-Type: application/json

{"userId":"vip01","password":"123456"}
```

响应 `accessToken`，后续请求：

```http
Authorization: Bearer <token>
```

测试账号（默认密码 `123456`）：`user1` / `vip01` / `admin01`  
**所有 `/api/agent/**` 接口须携带 `Authorization: Bearer <token>`**（先 `POST /api/auth/login`）。

环境变量：`JWT_SECRET`（≥32 字符）

**旧库升级**（若启动报 `Unknown column 'password'`）：应用会自动 `ALTER TABLE`；也可手动执行 `sql/migrate-add-user-password.sql`。

## 严格准确模式（默认开启）

政策/FAQ 类问题（非查单、非工单）**100% 忠于知识库**：

```yaml
agent:
  chat:
    strict-knowledge-accuracy: true   # 有命中→仅原文；无命中→固定话术，不调 LLM
  rag:
    strict-keyword-only: true         # 严格模式下检索仅用关键词（可复现、可评测）
```

| 场景 | 行为 |
|------|------|
| 知识库有命中 | `KnowledgeReplyFormatter` 输出原文 + 礼貌用语 |
| 知识库无命中 | 固定「暂无相关知识…」，**禁止 LLM 猜测** |
| 查单/工单 | 仍走 LLM + Tool（业务数据来自 DB） |

关闭严格模式可恢复「快车道 + LLM 兜底」以提升口语召回与体验。

## RAG 检索（默认 hybrid）

- **默认**：关键词 + DashVector 向量 **hybrid** 合并去重
- 未配置 DashVector 时自动退化为纯关键词
- 配置项：`agent.rag.hybrid-enabled: true`

**检索方案对比与 10 条 QA 命中率评测** → [docs/RAG-COMPARISON.md](docs/RAG-COMPARISON.md)

| 接口 | 说明 |
|------|------|
| `GET /api/agent/knowledge/search?q=...&mode=hybrid` | `mode=keyword\|vector\|hybrid` |
| `GET /api/agent/knowledge/eval` | 10 条 QA 评测（需 ADMIN） |
| `POST /api/agent/knowledge/reload` | 热加载知识库（ADMIN） |

```bash
# 单元测试（默认 mvn test，无需 Docker）
mvn test

# RAG 评测
mvn test -Dtest=RagRetrievalEvaluationTest

# 集成测试（需 Docker Desktop 已启动）
mvn test -Dgroups=integration
```

**Windows `InvalidPathException: Illegal char \"`\"`**：多为 Docker 未安装/未启动，或环境变量 `DOCKER_HOST` 带了多余引号。处理：

1. 确认 `docker version` 在终端可执行  
2. 检查并去掉 `DOCKER_HOST` 两侧引号（系统环境变量 / IDE Run Configuration）  
3. 无 Docker 时勿跑 `-Dgroups=integration`；单元测试 `mvn test` 不受影响  
4. 强制跳过集成测试：`set INTEGRATION_TEST_DOCKER=false`
```

## 会话管理（生产级）

- 服务端签发 **UUID** `conversationId`，写入 `t_conversation` 并校验归属（JWT userId）。
- Redis ChatMemory / Agent Trace 均以该 UUID 为键，**禁止**客户端自行拼接 `userId:sessionId`。
- 登录后前端调用 `GET /api/agent/conversations/current` 获取或创建默认会话；可 `POST` 新建多会话。

## Agent 链路追踪

默认开启结构化日志（logger `AGENT_TRACE`），思考模式每轮输出 **plan / tool / reflect**：

```text
AGENT_TRACE traceId=... phase=PLAN payload={"goal":"...","steps":[...]}
AGENT_TRACE traceId=... phase=TOOL tool=searchKnowledge ...
AGENT_TRACE traceId=... phase=REFLECT payload={"satisfied":true,...}
```

| 配置 | 说明 |
|------|------|
| `agent.trace.db-enabled=true` | 落库 `t_agent_trace`，`GET /api/agent/trace?conversationId=`（ADMIN） |
| `agent.trace.langfuse-enabled=true` | 上报 Langfuse（需 `LANGFUSE_PUBLIC_KEY` / `LANGFUSE_SECRET_KEY`） |

## 主要 API

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/auth/login` | 登录获取 JWT |
| GET | `/api/auth/me` | 当前用户（需 Bearer） |
| POST | `/api/agent/chat` | 对话（`conversationId` + `thinkMode`） |
| POST | `/api/agent/conversations` | 创建会话（返回 UUID） |
| GET | `/api/agent/conversations` | 当前用户会话列表 |
| GET | `/api/agent/conversations/current` | 最近活跃会话（无则自动创建） |
| DELETE | `/api/agent/conversations/{id}/memory` | 清空指定会话记忆 |
| GET | `/api/agent/knowledge/search` | 知识库检索 |
| GET | `/api/agent/knowledge/eval` | RAG 命中率评测 |
| GET | `/api/agent/trace?conversationId=` | Agent trace 查询（ADMIN，需 db-enabled） |
| POST | `/api/agent/workorder/test-send` | 测试工单 |

## 前端

```bash
cd frontend && npm install && npm run dev
```

详见 [frontend/README.md](frontend/README.md)

## 知识库

`knowledge/knowledge.txt`，格式见 [knowledge/README.md](knowledge/README.md)
