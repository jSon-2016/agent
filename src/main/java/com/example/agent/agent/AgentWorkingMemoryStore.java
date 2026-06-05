package com.example.agent.agent;

import com.example.agent.config.ChatMemoryProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;

/**
 * Agent 工作记忆 Redis 存储。
 * <p>
 * 会话级保存本轮规划、执行与反思的文本摘要，供后续用户轮次延续 Agent 上下文；
 * 与 Spring AI ChatMemory 分离，专用于思考模式下的结构化工作记忆。
 * </p>
 */
@Component
public class AgentWorkingMemoryStore {

    /** 日志记录器 */
    private static final Logger log = LoggerFactory.getLogger(AgentWorkingMemoryStore.class);
    /** Redis 键前缀 */
    private static final String KEY_PREFIX = "agent:working:";

    /** Redis 字符串操作 */
    private final StringRedisTemplate redisTemplate;
    /** 记忆条目 TTL */
    private final Duration ttl;
    /** JSON 序列化器 */
    private final ObjectMapper objectMapper;

    /**
     * 构造工作记忆存储。
     *
     * @param redisTemplate         Redis 模板
     * @param chatMemoryProperties  记忆 TTL 等配置
     */
    public AgentWorkingMemoryStore(StringRedisTemplate redisTemplate,
                                   ChatMemoryProperties chatMemoryProperties) {
        this.redisTemplate = redisTemplate;
        this.ttl = Duration.ofHours(chatMemoryProperties.getTtlHours());
        this.objectMapper = new ObjectMapper();
    }

    /**
     * 加载指定会话的工作记忆摘要文本。
     *
     * @param conversationId 会话标识
     * @return 摘要文本，不存在或解析失败时返回空串
     */
    public String load(String conversationId) {
        String json = redisTemplate.opsForValue().get(key(conversationId));
        if (!StringUtils.hasText(json)) {
            return "";
        }
        try {
            AgentWorkingMemory memory = objectMapper.readValue(json, AgentWorkingMemory.class);
            return memory.summary() != null ? memory.summary() : "";
        } catch (JsonProcessingException e) {
            log.warn("读取 Agent 工作记忆失败: {}", conversationId, e);
            return "";
        }
    }

    /**
     * 保存工作记忆摘要至 Redis 并设置 TTL。
     *
     * @param conversationId 会话标识
     * @param summary        摘要文本
     */
    public void save(String conversationId, String summary) {
        if (!StringUtils.hasText(summary)) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(new AgentWorkingMemory(summary));
            redisTemplate.opsForValue().set(key(conversationId), json, ttl);
        } catch (JsonProcessingException e) {
            log.error("保存 Agent 工作记忆失败: {}", conversationId, e);
        }
    }

    /**
     * 清除指定会话的工作记忆。
     *
     * @param conversationId 会话标识
     */
    public void clear(String conversationId) {
        redisTemplate.delete(key(conversationId));
    }

    /**
     * 生成 Redis 完整键名。
     *
     * @param conversationId 会话标识
     * @return 带前缀的键
     */
    private static String key(String conversationId) {
        return KEY_PREFIX + conversationId;
    }

    /**
     * Redis 中持久化的工作记忆 JSON 结构。
     *
     * @param summary 文本摘要
     */
    private record AgentWorkingMemory(String summary) {
    }
}
