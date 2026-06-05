package com.example.agent.memory;

import com.example.agent.config.ChatMemoryProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 基于 Redis 的 Spring AI 会话记忆仓储实现。
 * <p>
 * 将每个 conversationId 下的消息列表序列化为 {@link StoredChatMessage} JSON 数组存储，
 * 支持 TTL 过期；实现 {@link ChatMemoryRepository} 供 ChatMemory 组件使用。
 * </p>
 */
@Repository
public class RedisChatMemoryRepository implements ChatMemoryRepository {

    /** 日志记录器 */
    private static final Logger log = LoggerFactory.getLogger(RedisChatMemoryRepository.class);
    /** Redis 键前缀 */
    private static final String KEY_PREFIX = "chat:memory:";

    /** Redis 字符串操作 */
    private final StringRedisTemplate redisTemplate;
    /** JSON 序列化器 */
    private final ObjectMapper objectMapper;
    /** 记忆条目 TTL */
    private final Duration ttl;

    /**
     * 构造 Redis 会话记忆仓储。
     *
     * @param redisTemplate Redis 模板
     * @param properties    记忆 TTL 等配置
     */
    public RedisChatMemoryRepository(StringRedisTemplate redisTemplate,
                                     ChatMemoryProperties properties) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = new ObjectMapper();
        this.ttl = Duration.ofHours(properties.getTtlHours());
    }

    /**
     * 列出所有已存储的会话 ID（通过 Redis 键扫描）。
     *
     * @return 会话 ID 列表
     */
    @Override
    public List<String> findConversationIds() {
        var keys = redisTemplate.keys(KEY_PREFIX + "*");
        if (keys == null || keys.isEmpty()) {
            return List.of();
        }
        return keys.stream()
                .map(k -> k.substring(KEY_PREFIX.length()))
                .toList();
    }

    /**
     * 按会话 ID 加载完整消息历史。
     *
     * @param conversationId 会话标识
     * @return Message 列表，不存在或解析失败时返回空列表
     */
    @Override
    public List<Message> findByConversationId(String conversationId) {
        String json = redisTemplate.opsForValue().get(key(conversationId));
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            List<StoredChatMessage> stored = objectMapper.readValue(json, new TypeReference<>() {});
            List<Message> messages = new ArrayList<>();
            for (StoredChatMessage item : stored) {
                messages.add(toMessage(item));
            }
            return messages;
        } catch (Exception e) {
            log.warn("读取会话记忆失败: conversationId={}", conversationId, e);
            return List.of();
        }
    }

    /**
     * 覆盖保存指定会话的全部消息（带 TTL）。
     *
     * @param conversationId 会话标识
     * @param messages       消息列表
     */
    @Override
    public void saveAll(String conversationId, List<Message> messages) {
        try {
            List<StoredChatMessage> stored = messages.stream().map(this::fromMessage).toList();
            String json = objectMapper.writeValueAsString(stored);
            redisTemplate.opsForValue().set(key(conversationId), json, ttl);
        } catch (Exception e) {
            log.error("保存会话记忆失败: conversationId={}", conversationId, e);
        }
    }

    /**
     * 删除指定会话的全部记忆。
     *
     * @param conversationId 会话标识
     */
    @Override
    public void deleteByConversationId(String conversationId) {
        redisTemplate.delete(key(conversationId));
    }

    /**
     * 生成 Redis 完整键名。
     *
     * @param conversationId 会话标识
     * @return 带前缀的键
     */
    private String key(String conversationId) {
        return KEY_PREFIX + conversationId;
    }

    /**
     * 将 Spring AI Message 转为可序列化的 StoredChatMessage。
     *
     * @param message 原始消息
     * @return 存储结构
     */
    private StoredChatMessage fromMessage(Message message) {
        return new StoredChatMessage(message.getMessageType().name(), message.getText());
    }

    /**
     * 将 StoredChatMessage 还原为对应类型的 Message 实例。
     *
     * @param stored 存储结构
     * @return Message 实例
     */
    private Message toMessage(StoredChatMessage stored) {
        MessageType type = MessageType.valueOf(stored.type());
        return switch (type) {
            case USER -> new UserMessage(stored.content());
            case ASSISTANT -> new AssistantMessage(stored.content());
            case SYSTEM -> new SystemMessage(stored.content());
            default -> new UserMessage(stored.content());
        };
    }
}
