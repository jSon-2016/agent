# 智能客服 Agent 前端

基于 React + Vite + TypeScript，对接后端 Spring Boot Agent 接口。

## 功能

| 页签 | 接口 | 说明 |
|------|------|------|
| 对话 | `POST /api/agent/chat`、`GET/POST /api/agent/conversations`、`DELETE .../memory` | 严格准确 FAQ + 会话选择 + 可选思考模式 |
| 知识库 | `GET /api/agent/knowledge/search`、`POST /api/agent/knowledge/reload` | 默认 hybrid；重载需 ADMIN |
| 工单 | `POST /api/agent/workorder/test-send` | VIP/ADMIN |
| 调试 | `GET /api/agent/knowledge/eval`、`GET /api/agent/trace` | 仅 ADMIN 可见 |

## 认证

1. 顶栏选择用户，输入密码（默认 `123456`），点击 **JWT 登录**。
2. 所有需登录接口携带 `Authorization: Bearer <token>`（未登录无法调用 `/api/agent/chat` 等）。
3. 页面加载时会调用 `GET /api/auth/me` 校验已保存 Token；过期则自动清除并提示重新登录。
4. 业务接口返回 **401** 时同样清除 Token 并弹出提示。

测试账号（与 `sql/init.sql` 一致）：

| userId | 角色 | 能力 |
|--------|------|------|
| `user1` | USER | 对话 |
| `vip01` | VIP | 对话、工单 |
| `admin01` | ADMIN | 对话、工单、知识库重载、RAG 评测、Trace |

## 会话标识

- 登录后自动调用 `GET /api/agent/conversations/current`，获取或创建默认会话。
- `conversationId` 为服务端 UUID，存在 `t_conversation` 并校验 JWT 归属。
- 对话页可切换历史会话或「新建会话」；顶栏展示当前 UUID，便于 Trace 查询。

## 与后端「严格准确模式」

后端默认开启 `agent.chat.strict-knowledge-accuracy`：

- 政策类 FAQ：**只输出知识库原文**，无命中则固定话术，**不调大模型**。
- **思考模式**开关只影响查单、工单等工具类问题，不影响 FAQ 严格路径。

## 开发

```bash
npm install
npm run dev
```

默认代理 `http://localhost:8080`（见 `vite.config.ts`）。

## 构建

```bash
npm run build
```

产物在 `dist/`。

## 调试页（ADMIN）

- **RAG 评测**：对 10 条固定 QA 统计 keyword / vector / hybrid 命中率。
- **Agent Trace**：需后端 `agent.trace.db-enabled=true` 且 MySQL 表 `t_agent_trace` 有数据；可按 conversationId 或 traceId 查询。
