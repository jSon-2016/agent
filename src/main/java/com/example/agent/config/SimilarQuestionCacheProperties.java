package com.example.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 相似问题缓存配置属性。
 * <p>
 * 绑定 {@code agent.cache} 前缀，控制 RAG 检索结果与完整对话回复的 Redis 缓存策略。
 * </p>
 */
@ConfigurationProperties(prefix = "agent.cache")
public class SimilarQuestionCacheProperties {

    /** 是否缓存 RAG / 知识库检索结果 */
    private boolean ragEnabled = true;

    /** 是否缓存完整对话回复（相同/类似问法） */
    private boolean chatEnabled = true;

    /** 缓存过期时间（小时） */
    private long ttlHours = 24;

    /**
     * 是否启用 RAG 检索结果缓存。
     *
     * @return 启用时返回 {@code true}
     */
    public boolean isRagEnabled() {
        return ragEnabled;
    }

    /**
     * 设置是否启用 RAG 缓存。
     *
     * @param ragEnabled 是否启用
     */
    public void setRagEnabled(boolean ragEnabled) {
        this.ragEnabled = ragEnabled;
    }

    /**
     * 是否启用完整对话回复缓存。
     *
     * @return 启用时返回 {@code true}
     */
    public boolean isChatEnabled() {
        return chatEnabled;
    }

    /**
     * 设置是否启用对话回复缓存。
     *
     * @param chatEnabled 是否启用
     */
    public void setChatEnabled(boolean chatEnabled) {
        this.chatEnabled = chatEnabled;
    }

    /**
     * 获取缓存过期时间（小时）。
     *
     * @return TTL 小时数
     */
    public long getTtlHours() {
        return ttlHours;
    }

    /**
     * 设置缓存过期时间（小时）。
     *
     * @param ttlHours TTL 小时数
     */
    public void setTtlHours(long ttlHours) {
        this.ttlHours = ttlHours;
    }
}
