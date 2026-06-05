package com.example.agent.config;

import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 按场景构建 Spring AI {@link ChatOptions}，统一 temperature / top_p / model 策略。
 */
@Component
public class LlmChatOptionsFactory {

    private final AgentLlmProperties llmProperties;

    public LlmChatOptionsFactory(AgentLlmProperties llmProperties) {
        this.llmProperties = llmProperties;
    }

    /** 普通对话 + 工具调用 */
    public ChatOptions chatOptions() {
        return build(llmProperties.getTemperature(), llmProperties.getModel());
    }

    /** Agent 规划（结构化 JSON） */
    public ChatOptions planOptions() {
        return build(llmProperties.resolvePlanTemperature(), llmProperties.getModel());
    }

    /** Agent 执行（含工具） */
    public ChatOptions executeOptions() {
        return build(llmProperties.resolveExecuteTemperature(), llmProperties.getModel());
    }

    /** Agent 反思（结构化 JSON） */
    public ChatOptions reflectOptions() {
        return build(llmProperties.resolveReflectTemperature(), llmProperties.getModel());
    }

    /**
     * 意图分类：优先 intent 专用小模型，温度默认 0。
     *
     * @param intentModel {@code agent.intent.model}，可为空则回退 {@code agent.llm.model}
     */
    public ChatOptions intentOptions(String intentModel) {
        String model = StringUtils.hasText(intentModel) ? intentModel : llmProperties.getModel();
        return build(llmProperties.getIntentTemperature(), model);
    }

    private ChatOptions build(double temperature, String model) {
        var builder = ChatOptions.builder().temperature(temperature);
        if (StringUtils.hasText(model)) {
            builder.model(model);
        }
        Double topP = llmProperties.getTopP();
        if (topP != null) {
            builder.topP(topP);
        }
        return builder.build();
    }
}
