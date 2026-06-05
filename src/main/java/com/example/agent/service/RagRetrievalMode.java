package com.example.agent.service;

/**
 * 知识库检索策略：用于对比评测与 API 参数 mode。
 */
public enum RagRetrievalMode {

    /** 仅关键词包含匹配（本地，毫秒级） */
    KEYWORD,

    /** 仅 DashVector 向量相似度（需配置向量库） */
    VECTOR,

    /** 关键词 + 向量结果合并去重（默认） */
    HYBRID;

    public static RagRetrievalMode from(String value) {
        if (value == null || value.isBlank()) {
            return HYBRID;
        }
        return switch (value.trim().toLowerCase()) {
            case "keyword", "kw" -> KEYWORD;
            case "vector", "vec" -> VECTOR;
            default -> HYBRID;
        };
    }
}
