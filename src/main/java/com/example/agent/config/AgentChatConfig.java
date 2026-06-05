package com.example.agent.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Agent 对话客户端配置类。
 * <p>
 * 注册 Spring AI {@link ChatClient} Bean，并默认挂载会话记忆 Advisor。
 * </p>
 */
@Configuration
public class AgentChatConfig {

    /**
     * 构建带会话记忆的 ChatClient 实例。
     * <p>
     * 通过 {@link MessageChatMemoryAdvisor} 自动维护多轮对话上下文。
     * </p>
     *
     * @param builder                   ChatClient 构建器（由 Spring AI 自动注入）
     * @param messageChatMemoryAdvisor  消息级会话记忆 Advisor
     * @return 配置完成的 ChatClient
     */
    @Bean
    public ChatClient chatClient(ChatClient.Builder builder,
                                 MessageChatMemoryAdvisor messageChatMemoryAdvisor) {
        return builder
                .defaultSystem("""
                        你是电商智能客服。准确性优先：政策/规则类问题必须先调用 searchKnowledge，仅依据返回原文作答，禁止编造流程或时效。
                        查单、物流、工单类问题使用 queryOrder、createWorkOrder 等工具，以工具返回为准。
                        知识库无相关内容时说明需进一步核实，不要猜测。拒答与电商无关的话题。
                        """)
                .defaultAdvisors(messageChatMemoryAdvisor)
                .build();
    }
}
