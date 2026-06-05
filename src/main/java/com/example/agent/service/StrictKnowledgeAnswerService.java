package com.example.agent.service;

import com.example.agent.intent.ChatIntentType;
import com.example.agent.intent.RegexChatIntentFallback;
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
 * 严格准确模式：政策/FAQ 类问题只输出知识库原文，未命中时不让大模型猜测。
 * <p>
 * 开启 {@code agent.chat.strict-knowledge-accuracy=true} 时，
 * 非工具类问题一律走本服务，保证答复与 {@code knowledge.txt} 一致。
 * </p>
 */
@Service
public class StrictKnowledgeAnswerService {

    /** 知识库无命中时的固定话术（不调用 LLM） */
    public static final String NO_KNOWLEDGE_REPLY =
            "暂无相关知识，如需进一步帮助请联系人工客服。";

    private final RAGService ragService;
    private final KnowledgeReplyFormatter formatter;
    private final AgentChatProperties chatProperties;
    private final AgentRagProperties ragProperties;
    private final ChatIntentDetector chatIntentDetector;
    private final ChatMemory chatMemory;

    public StrictKnowledgeAnswerService(RAGService ragService,
                                        KnowledgeReplyFormatter formatter,
                                        AgentChatProperties chatProperties,
                                        AgentRagProperties ragProperties,
                                        ChatIntentDetector chatIntentDetector,
                                        ChatMemory chatMemory) {
        this.ragService = ragService;
        this.formatter = formatter;
        this.chatProperties = chatProperties;
        this.ragProperties = ragProperties;
        this.chatIntentDetector = chatIntentDetector;
        this.chatMemory = chatMemory;
    }

    /**
     * 严格模式下尝试作答。
     *
     * @return 若适用严格模式（非工具意图）则始终有值；需走工具/LLM 时返回 empty
     */
    public Optional<String> tryAnswerStrict(String userMessage, String conversationId) {
        if (!chatProperties.isStrictKnowledgeAccuracy()) {
            return Optional.empty();
        }
        if (chatIntentDetector.needsTools(userMessage)) {
            return Optional.empty();
        }
        if (RegexChatIntentFallback.classify(userMessage) == ChatIntentType.TOOL) {
            return Optional.empty();
        }
        List<KnowledgeHit> hits = RagMetricsContext.callWith(RagRetrievalSource.STRICT,
                () -> retrieveForStrictAccuracy(userMessage));
        String reply = hits.isEmpty() ? NO_KNOWLEDGE_REPLY : formatter.format(hits);
        appendMemory(conversationId, userMessage, reply);
        return Optional.of(reply);
    }

    /**
     * 严格检索：默认仅关键词（可复现、可评测）；可配置为 hybrid。
     */
    List<KnowledgeHit> retrieveForStrictAccuracy(String question) {
        if (ragProperties.isStrictKeywordOnly()) {
            return ragService.searchHitsByKeyword(question);
        }
        if (ragProperties.isHybridEnabled()) {
            return ragService.searchHitsHybrid(question);
        }
        return ragService.searchHitsByKeyword(question);
    }

    private void appendMemory(String conversationId, String userMessage, String reply) {
        chatMemory.add(conversationId, List.<Message>of(
                new UserMessage(userMessage),
                new AssistantMessage(reply)));
    }
}
