package com.example.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 对话会话记忆配置属性。
 * <p>
 * 绑定 {@code agent.memory} 前缀，控制每个会话保留的消息条数及 Redis 过期时间。
 * </p>
 */
@ConfigurationProperties(prefix = "agent.memory")
public class ChatMemoryProperties {

    /** 每个会话保留的最大消息条数（含 user + assistant） */
    private int maxMessages = 20;

    /** Redis 中会话记忆过期时间（小时） */
    private int ttlHours = 72;

    /**
     * 获取每个会话最大消息条数。
     *
     * @return 最大消息条数
     */
    public int getMaxMessages() {
        return maxMessages;
    }

    /**
     * 设置每个会话最大消息条数。
     *
     * @param maxMessages 最大消息条数
     */
    public void setMaxMessages(int maxMessages) {
        this.maxMessages = maxMessages;
    }

    /**
     * 获取 Redis 会话记忆过期时间（小时）。
     *
     * @return TTL 小时数
     */
    public int getTtlHours() {
        return ttlHours;
    }

    /**
     * 设置 Redis 会话记忆过期时间（小时）。
     *
     * @param ttlHours TTL 小时数
     */
    public void setTtlHours(int ttlHours) {
        this.ttlHours = ttlHours;
    }
}
