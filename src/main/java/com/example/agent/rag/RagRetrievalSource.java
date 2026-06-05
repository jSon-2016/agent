package com.example.agent.rag;

/**
 * 线上 RAG 检索来源（用于 SLA 分路径统计）。
 */
public enum RagRetrievalSource {

    /** strict-knowledge 严格 FAQ 路径 */
    STRICT,
    /** 快车道直出 */
    FAST_PATH,
    /** Agent 工具 searchKnowledge */
    TOOL,
    /** 思考模式预检索 */
    AGENT_PREFETCH,
    /** 默认对话链路 */
    CHAT,
    /** Admin 手动调 /knowledge/search */
    MANUAL,
    /** 离线评测，不计入线上 SLA */
    EVAL
}
