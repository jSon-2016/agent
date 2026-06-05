package com.example.agent.service;

import com.example.agent.intent.ChatIntentType;
import com.example.agent.config.SimilarQuestionCacheProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;

/**
 * 相似问题 Redis 缓存服务。
 * <p>
 * 将归一化后的用户问题映射为 SHA-256 键，分别缓存 RAG 检索结果与对话回复，
 * 加速重复 FAQ 类查询。
 * </p>
 */
@Service
public class RepeatedQuestionCacheService {

    /** RAG 检索结果缓存键前缀 */
    private static final String PREFIX_RAG = "faq:rag:";
    /** 对话回复缓存键前缀 */
    private static final String PREFIX_CHAT = "faq:chat:";
    /** 意图分类缓存键前缀（FAQ / TOOL） */
    private static final String PREFIX_INTENT = "faq:intent:";

    /** Redis 字符串操作模板 */
    private final StringRedisTemplate redisTemplate;
    /** 缓存 TTL 等配置 */
    private final SimilarQuestionCacheProperties properties;

    /**
     * 构造相似问题缓存服务。
     *
     * @param redisTemplate Redis 模板
     * @param properties    缓存配置
     */
    public RepeatedQuestionCacheService(StringRedisTemplate redisTemplate,
                                        SimilarQuestionCacheProperties properties) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
    }

    /**
     * 读取 RAG 检索结果的缓存。
     *
     * @param question 用户问题
     * @return 缓存命中时返回 Optional 包装的答案
     */
    public Optional<String> getRagAnswer(String question) {
        if (!properties.isRagEnabled()) {
            return Optional.empty();
        }
        return get(PREFIX_RAG, question);
    }

    /**
     * 写入 RAG 检索结果缓存。
     *
     * @param question 用户问题
     * @param answer   RAG 答案文本
     */
    public void putRagAnswer(String question, String answer) {
        if (!properties.isRagEnabled() || !StringUtils.hasText(answer)) {
            return;
        }
        put(PREFIX_RAG, question, answer);
    }

    /**
     * 读取对话回复缓存。
     *
     * @param question 用户问题
     * @return 缓存命中时返回 Optional 包装的回复
     */
    public Optional<String> getChatAnswer(String question) {
        if (!properties.isChatEnabled()) {
            return Optional.empty();
        }
        return get(PREFIX_CHAT, question);
    }

    /**
     * 写入对话回复缓存。
     *
     * @param question 用户问题
     * @param answer   助手回复
     */
    public void putChatAnswer(String question, String answer) {
        if (!properties.isChatEnabled() || !StringUtils.hasText(answer)) {
            return;
        }
        put(PREFIX_CHAT, question, answer);
    }

    /**
     * 读取意图分类缓存。
     */
    public Optional<ChatIntentType> getIntent(String question) {
        Optional<String> raw = get(PREFIX_INTENT, question);
        return raw.map(value -> ChatIntentType.fromLabel(value));
    }

    /**
     * 写入意图分类缓存。
     */
    public void putIntent(String question, ChatIntentType intent) {
        if (intent == null) {
            return;
        }
        put(PREFIX_INTENT, question, intent.name());
    }

    /**
     * 清空 FAQ 相关缓存（知识库重载时调用）。
     */
    public void evictAllFaq() {
        deleteByPrefix(PREFIX_RAG);
        deleteByPrefix(PREFIX_CHAT);
    }

    /**
     * 清空所有 RAG 相关缓存（知识库重载时调用）。
     * @deprecated 请使用 {@link #evictAllFaq()}
     */
    @Deprecated
    public void evictRag() {
        evictAllFaq();
    }

    /**
     * 从 Redis 读取指定前缀下的缓存值。
     *
     * @param prefix   键前缀
     * @param question 用户问题
     * @return 缓存值 Optional
     */
    private Optional<String> get(String prefix, String question) {
        String key = cacheKey(prefix, question);
        if (key.isEmpty()) {
            return Optional.empty();
        }
        String value = redisTemplate.opsForValue().get(key);
        return StringUtils.hasText(value) ? Optional.of(value) : Optional.empty();
    }

    /**
     * 写入 Redis 并设置 TTL。
     *
     * @param prefix   键前缀
     * @param question 用户问题
     * @param answer   缓存内容
     */
    private void put(String prefix, String question, String answer) {
        String key = cacheKey(prefix, question);
        if (key.isEmpty()) {
            return;
        }
        redisTemplate.opsForValue().set(key, answer, Duration.ofHours(properties.getTtlHours()));
    }

    /**
     * 生成完整 Redis 键：前缀 + 归一化问题的 SHA-256 十六进制。
     *
     * @param prefix   键前缀
     * @param question 用户问题
     * @return Redis 键，归一化后为空则返回空串
     */
    private String cacheKey(String prefix, String question) {
        String normalized = QuestionNormalizer.normalize(question);
        if (!StringUtils.hasText(normalized)) {
            return "";
        }
        return prefix + sha256(normalized);
    }

    /**
     * 按前缀批量删除 Redis 键。
     *
     * @param prefix 键前缀
     */
    private void deleteByPrefix(String prefix) {
        var keys = redisTemplate.keys(prefix + "*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }

    /**
     * 计算字符串的 SHA-256 十六进制摘要。
     *
     * @param input 输入字符串
     * @return 十六进制哈希
     */
    private static String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
