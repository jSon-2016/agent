# 知识库说明

## 文件格式

每行：`关键词|内容`，`#` 开头为注释。关键词可逗号分隔别名，例如：`发快递,快递,寄回|...`

## 向量索引（DashVector）

1. 复制根目录 `.env.example` → `.env`，填写：

| 变量 | 获取方式 |
|------|----------|
| `DASHSCOPE_API_KEY` | [灵积 API Key](https://dashscope.console.aliyun.com/apiKey)（向量化） |
| `DASHVECTOR_API_KEY` | DashVector 控制台 → API-KEY 管理 |
| `DASHVECTOR_ENDPOINT` | Cluster 详情 → Cluster Endpoint |

2. 启动：`.\scripts\start-backend.ps1`（Windows）或 `./scripts/start-backend.sh`（Linux）

应用启动加载知识库后，会自动将条目写入 DashVector Collection（默认名 `agent-knowledge`）。

**默认检索为 hybrid**（关键词 ∪ 向量，合并去重）；未配置 DashVector 时仅关键词。详见 [docs/RAG-COMPARISON.md](../docs/RAG-COMPARISON.md)。

未配置 DashVector 时，仅使用本地关键词匹配，不影响启动。

## 相似问题缓存

相同/类似问法（归一化后）的 RAG 与对话结果会缓存到 Redis，默认 TTL 24 小时。知识库 `reload` 后会清空 RAG 缓存。
