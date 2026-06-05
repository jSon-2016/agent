package com.example.agent.config;

import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 对话会话记忆配置类。
 * <p>
 * 注册滑动窗口式 {@link ChatMemory} 及 {@link MessageChatMemoryAdvisor}，
 * 支持多轮对话上下文持久化与自动注入。
 * </p>
 */
@Configuration
@EnableConfigurationProperties(ChatMemoryProperties.class)
public class ChatMemoryConfig {

    /**
     * 构建滑动窗口会话记忆实例。
     * <p>
     * 按 {@link ChatMemoryProperties#getMaxMessages()} 限制每个会话保留的消息条数。
     * </p>
     *
     * @param chatMemoryRepository 会话记忆持久化仓库（如 Redis）
     * @param properties           会话记忆配置属性
     * @return 配置完成的 ChatMemory
     */
    @Bean
    public ChatMemory chatMemory(ChatMemoryRepository chatMemoryRepository,
                                 ChatMemoryProperties properties) {
        return MessageWindowChatMemory.builder()
                .chatMemoryRepository(chatMemoryRepository)
                .maxMessages(properties.getMaxMessages())
                .build();
    }

    /**
     * 构建消息级会话记忆 Advisor。
     * <p>
     * 在 ChatClient 调用时自动读写会话历史，实现多轮对话。
     * </p>
     *
     * @param chatMemory 会话记忆实例
     * @return MessageChatMemoryAdvisor
     */
    @Bean
    public MessageChatMemoryAdvisor messageChatMemoryAdvisor(ChatMemory chatMemory) {
        return MessageChatMemoryAdvisor.builder(chatMemory).build();
    }
}
