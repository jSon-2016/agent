package com.example.agent.intent;

import com.example.agent.config.AgentIntentProperties;
import com.example.agent.config.LlmChatOptionsFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 小模型意图分类：FAQ（知识库） vs TOOL（查单/工单）。
 */
@Component
public class LlmChatIntentClassifier {

    private static final Logger log = LoggerFactory.getLogger(LlmChatIntentClassifier.class);

    public static final String SYSTEM_PROMPT = """
            你是电商客服意图分类器。根据用户一句话判断路由，仅输出 JSON，不要任何其它文字：
            {"intent":"FAQ"} 或 {"intent":"TOOL"}

            FAQ：政策、规则、流程类咨询——退换货、发票、保修、运费、快递、到账时间、如何操作（不涉及具体订单号）。
            TOOL：需要查具体订单或提交售后——查订单/物流/状态、报订单号、申请退款、创建工单、投诉报修。

            示例：
            - 「退货政策是什么」→ FAQ
            - 「退款多久到账」→ FAQ
            - 「帮我查订单 ORD-2024-001」→ TOOL
            - 「我要对 ORD-001 申请退款」→ TOOL
            """;

    private final ChatClient intentChatClient;
    private final AgentIntentProperties properties;
    private final LlmChatOptionsFactory llmChatOptionsFactory;

    public LlmChatIntentClassifier(@Qualifier("intentChatClient") ChatClient intentChatClient,
                                   AgentIntentProperties properties,
                                   LlmChatOptionsFactory llmChatOptionsFactory) {
        this.intentChatClient = intentChatClient;
        this.properties = properties;
        this.llmChatOptionsFactory = llmChatOptionsFactory;
    }

    /**
     * @return 分类结果；失败返回 empty 由调用方回退正则
     */
    public java.util.Optional<ChatIntentType> classify(String message) {
        if (!properties.isLlmEnabled() || !StringUtils.hasText(message)) {
            return java.util.Optional.empty();
        }
        try {
            String raw = intentChatClient.prompt()
                    .user(message.trim())
                    .options(llmChatOptionsFactory.intentOptions(properties.getModel()))
                    .call()
                    .content();
            ChatIntentType parsed = IntentJsonParser.parse(raw);
            if (parsed == null) {
                log.warn("意图分类 JSON 解析失败: {}", truncate(raw));
                return java.util.Optional.empty();
            }
            log.debug("意图分类 LLM: message={} intent={}", truncate(message), parsed);
            return java.util.Optional.of(parsed);
        } catch (Exception e) {
            log.warn("意图分类 LLM 调用失败，将回退正则: {}", e.getMessage());
            return java.util.Optional.empty();
        }
    }

    private static String truncate(String s) {
        if (s == null) {
            return "";
        }
        return s.length() <= 120 ? s : s.substring(0, 120) + "...";
    }
}
