package com.example.agent.config;

import com.example.agent.intent.LlmChatIntentClassifier;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 意图分类专用 ChatClient（小模型、低 temperature、无会话记忆）。
 */
@Configuration
public class IntentChatConfig {

    @Bean
    public ChatClient intentChatClient(ChatModel chatModel) {
        return ChatClient.builder(chatModel)
                .defaultSystem(LlmChatIntentClassifier.SYSTEM_PROMPT)
                .build();
    }
}
