package com.example.agent.service;

import com.example.agent.config.AgentChatProperties;
import com.example.agent.config.AgentRagProperties;
import com.example.agent.dto.KnowledgeHit;
import com.example.agent.rag.RagMetricsContext;
import com.example.agent.rag.RagRetrievalSource;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * 知识库快车道服务。
 * <p>
 * 当用户问题命中本地/向量知识库且无需业务工具时，直接组装标准回复并写入会话记忆，
 * 跳过大模型调用以降低延迟与成本。
 * </p>
 */
@Service
public class KnowledgeFastPathService {

    /** RAG 检索服务 */
    private final RAGService ragService;
    /** 知识回复格式化器 */
    private final KnowledgeReplyFormatter formatter;
    /** 相似问题缓存 */
    private final RepeatedQuestionCacheService questionCacheService;
    /** 对话配置（快车道开关等） */
    private final AgentChatProperties chatProperties;
    /** RAG 检索配置（hybrid 等） */
    private final AgentRagProperties ragProperties;
    /** Spring AI 会话记忆 */
    private final ChatMemory chatMemory;

    /**
     * 构造快车道服务。
     *
     * @param ragService            RAG 服务
     * @param formatter             回复格式化器
     * @param questionCacheService  相似问题缓存
     * @param chatProperties        对话配置
     * @param chatMemory            会话记忆
     */
    public KnowledgeFastPathService(RAGService ragService,
                                    KnowledgeReplyFormatter formatter,
                                    RepeatedQuestionCacheService questionCacheService,
                                    AgentChatProperties chatProperties,
                                    AgentRagProperties ragProperties,
                                    ChatMemory chatMemory) {
        this.ragService = ragService;
        this.formatter = formatter;
        this.questionCacheService = questionCacheService;
        this.chatProperties = chatProperties;
        this.ragProperties = ragProperties;
        this.chatMemory = chatMemory;
    }

    /**
     * 尝试通过知识库快车道回答用户问题。
     *
     * @param userMessage    用户输入
     * @param conversationId 会话标识
     * @return 命中时返回 Optional 包装的回复，否则 empty
     */
    public Optional<String> tryAnswer(String userMessage, String conversationId) {
        if (!chatProperties.isFastKnowledgeEnabled()) {
            return Optional.empty();
        }
        // 优先读相似问题缓存（严格准确模式下跳过，避免旧答案）
        if (!chatProperties.isStrictKnowledgeAccuracy()) {
            var cached = questionCacheService.getChatAnswer(userMessage);
            if (cached.isPresent()) {
                appendMemory(conversationId, userMessage, cached.get());
                return cached;
            }
        }
        // 默认 hybrid；关闭时仅关键词以保持极致延迟
        List<KnowledgeHit> hits = RagMetricsContext.callWith(RagRetrievalSource.FAST_PATH, () ->
                ragProperties.isHybridEnabled()
                        ? ragService.searchHitsHybrid(userMessage)
                        : ragService.searchHitsByKeyword(userMessage));
        if (hits.isEmpty()) {
            return Optional.empty();
        }
        String reply = formatter.format(hits);
        if (!chatProperties.isStrictKnowledgeAccuracy()) {
            questionCacheService.putChatAnswer(userMessage, reply);
        }
        appendMemory(conversationId, userMessage, reply);
        return Optional.of(reply);
    }

    /**
     * 将快车道问答追加到 Spring AI 会话记忆。
     *
     * @param conversationId 会话标识
     * @param userMessage    用户消息
     * @param reply          助手回复
     */
    private void appendMemory(String conversationId, String userMessage, String reply) {
        chatMemory.add(conversationId, List.<Message>of(
                new UserMessage(userMessage),
                new AssistantMessage(reply)));
    }
}
