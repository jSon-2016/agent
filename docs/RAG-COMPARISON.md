# 知识库检索方案对比

本项目支持三种 RAG 检索模式，默认 **hybrid（关键词 + 向量）**。

---

## 一、三种模式说明

| 模式 | 实现 | 优点 | 缺点 | 典型耗时 |
|------|------|------|------|----------|
| **keyword** | 用户问题 `contains` 知识库别名 | 极快、可解释、无外部依赖 | 口语/同义表达易漏召回 | &lt;10ms |
| **vector** | DashVector + text-embedding-v3 | 语义相似、别名泛化好 | 需向量库与 Embedding RTT、需建索引 | 100～500ms |
| **hybrid** | keyword 结果 ∪ vector 结果，按内容去重 | 兼顾速度与召回 | 向量化未配置时等同 keyword | 视配置而定 |

**默认策略：** `agent.rag.hybrid-enabled=true`，且 `agent.dashvector.enabled=true`。  
未配置 `DASHVECTOR_API_KEY` / `DASHVECTOR_ENDPOINT` 时，向量分支自动跳过，hybrid 退化为 keyword。

---

## 二、流程图

```mermaid
flowchart LR
    Q[用户问题] --> K[keyword 匹配]
    Q --> V[向量 Embedding]
    V --> DV[DashVector TopK]
    K --> M[合并去重]
    DV --> M
    M --> H[KnowledgeHit 列表]
```

---

## 三、代码入口

| 场景 | 类 / 接口 |
|------|-----------|
| 默认检索 | `RAGService.searchHits()` → `searchHitsHybrid()` |
| 指定模式 | `GET /api/agent/knowledge/search?q=...&mode=keyword\|vector\|hybrid` |
| Agent 工具 | `AgentTools.searchKnowledge` → `RAGService.search()` |
| 快车道 | `KnowledgeFastPathService`（hybrid 开启时同 hybrid） |
| 思考模式预检索 | `ReflectiveAgentService.prefetchKnowledge()` |

---

## 四、10 条 QA 评测

### 用例文件

`src/main/resources/eval/rag-qa-cases.json`（10 条，含 `mustContain` 关键短语）

### 运行方式

**方式 A：接口（需 admin01）**

```http
GET /api/agent/knowledge/eval
Authorization: Bearer <admin01 登录后的 token>
```

返回 JSON：`keyword` / `vector` / `hybrid` 各自命中数与命中率。

**方式 B：单元测试**

```bash
mvn test -Dtest=RagRetrievalEvaluationTest
```

控制台打印对比表（需配置 `DASHSCOPE_API_KEY`；向量库可选）。

### 命中判定规则

任一命中条目的 `content` 拼接后，须**同时包含**该用例 `mustContain` 中的全部短语。

### 预期结论（面试口述）

| 模式 | 预期命中率（向量库已配置且已索引） |
|------|-----------------------------------|
| keyword | 约 80%～100%（取决于问法是否含别名） |
| vector | 约 70%～100%（口语化问法更稳） |
| hybrid | **≥ keyword 且 ≥ vector**（取并集） |

*未配置 DashVector 时，vector 为 0%，hybrid 与 keyword 相同。*

---

## 五、配置项

```yaml
agent:
  rag:
    hybrid-enabled: true   # 默认检索与快车道是否 hybrid
  dashvector:
    enabled: true
    api-key: ${DASHVECTOR_API_KEY:}
    endpoint: ${DASHVECTOR_ENDPOINT:}
    collection-name: agent-knowledge
    dimension: 1024
    top-k: 3
    # 最低余弦相似度（DashVector 返回的是距离，代码按 1-距离 过滤）
    similarity-threshold: 0.4
```

启动后修改 `knowledge/knowledge.txt` 需：

```http
POST /api/agent/knowledge/reload
Authorization: Bearer <admin01 登录后的 token>
```

会同步重建 DashVector 索引。

---

## 六、面试一句话

> 默认 hybrid：关键词保证发票、退货等精确别名命中，向量补上「怎么开发票」这类口语表达；评测用 10 条 QA 对比三种模式命中率，证明 hybrid 召回不低于单一路径。
