package com.example.agent.service;

import com.example.agent.config.AgentIntentProperties;
import com.example.agent.intent.ChatIntentType;
import com.example.agent.intent.IntentClassificationResult;
import com.example.agent.intent.IntentClassificationSource;
import com.example.agent.intent.LlmChatIntentClassifier;
import com.example.agent.intent.RegexChatIntentFallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 对话意图检测：小模型分类 FAQ vs 查单/工单，失败时回退正则。
 */
@Component
public class ChatIntentDetector {

    private static final Logger log = LoggerFactory.getLogger(ChatIntentDetector.class);
    private static final int MESSAGE_PREVIEW_MAX = 200;

    private final AgentIntentProperties intentProperties;
    private final LlmChatIntentClassifier llmClassifier;
    private final RepeatedQuestionCacheService questionCacheService;

    public ChatIntentDetector(AgentIntentProperties intentProperties,
                              LlmChatIntentClassifier llmClassifier,
                              RepeatedQuestionCacheService questionCacheService) {
        this.intentProperties = intentProperties;
        this.llmClassifier = llmClassifier;
        this.questionCacheService = questionCacheService;
    }

    public boolean needsTools(String message) {
        return classifyDetailed(message).needsTools();
    }

    /**
     * 完整意图分类（含来源、耗时），供路由 / Trace / Admin 试跑。
     */
    public IntentClassificationResult classifyDetailed(String message) {
        if (!StringUtils.hasText(message)) {
            return IntentClassificationResult.blank();
        }
        String trimmed = message.trim();
        String preview = preview(trimmed);

        if (intentProperties.isCacheEnabled()) {
            var cached = questionCacheService.getIntent(trimmed);
            if (cached.isPresent()) {
                return toResult(cached.get(), IntentClassificationSource.CACHE, 0, preview);
            }
        }

        long start = System.nanoTime();
        Classification classification = classifyOnce(trimmed);

        if (intentProperties.isCacheEnabled()) {
            questionCacheService.putIntent(trimmed, classification.intent());
        }
        return toResult(classification.intent(), classification.source(), start, preview);
    }

    /** @deprecated 请使用 {@link #classifyDetailed(String)} */
    public ChatIntentType classify(String message) {
        return classifyDetailed(message).intent();
    }

    private Classification classifyOnce(String message) {
        // 查单/工单等高确定性 TOOL 优先于 LLM，避免「帮我查订单 ORD-xxx」被误判 FAQ
        if (intentProperties.isFallbackRegexEnabled()) {
            ChatIntentType regexTool = RegexChatIntentFallback.classify(message);
            if (regexTool == ChatIntentType.TOOL) {
                log.debug("意图分类正则优先(TOOL): message={}", preview(message));
                return new Classification(regexTool, IntentClassificationSource.REGEX);
            }
        }
        if (intentProperties.isLlmEnabled()) {
            var llm = llmClassifier.classify(message);
            if (llm.isPresent()) {
                return new Classification(llm.get(), IntentClassificationSource.LLM);
            }
        }
        if (intentProperties.isFallbackRegexEnabled()) {
            ChatIntentType regex = RegexChatIntentFallback.classify(message);
            log.debug("意图分类正则回退: message={} intent={}", message, regex);
            return new Classification(regex, IntentClassificationSource.REGEX);
        }
        return new Classification(ChatIntentType.FAQ, IntentClassificationSource.BLANK);
    }

    private static IntentClassificationResult toResult(ChatIntentType intent,
                                                       IntentClassificationSource source,
                                                       long startNanos,
                                                       String preview) {
        long durationMs = startNanos > 0
                ? Math.max(0, (System.nanoTime() - startNanos) / 1_000_000)
                : 0;
        return new IntentClassificationResult(intent, source, intent.needsTools(), durationMs, preview);
    }

    private static String preview(String message) {
        if (message.length() <= MESSAGE_PREVIEW_MAX) {
            return message;
        }
        return message.substring(0, MESSAGE_PREVIEW_MAX) + "...";
    }

    private record Classification(ChatIntentType intent, IntentClassificationSource source) {
    }
}
