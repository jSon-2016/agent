package com.example.agent;

import com.example.agent.config.AgentIntentProperties;
import com.example.agent.config.AgentLlmProperties;
import com.example.agent.config.AgentChatProperties;
import com.example.agent.config.AgentLoopProperties;
import com.example.agent.config.AgentRagProperties;
import com.example.agent.config.AgentTraceProperties;
import com.example.agent.config.JwtProperties;
import com.example.agent.config.ChatMemoryProperties;
import com.example.agent.config.DashVectorProperties;
import com.example.agent.config.KnowledgeBaseProperties;
import com.example.agent.config.SimilarQuestionCacheProperties;
import com.example.agent.config.WorkOrderMqProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * Agent 应用启动入口。
 * <p>
 * Spring Boot 主类，负责启动整个智能体服务。
 * 通过 {@link EnableConfigurationProperties} 注册知识库、聊天记忆、
 * DashVector、相似问缓存、Agent 循环及对话等相关配置属性类。
 * </p>
 */
@SpringBootApplication
@EnableConfigurationProperties({
        KnowledgeBaseProperties.class,
        ChatMemoryProperties.class,
        DashVectorProperties.class,
        SimilarQuestionCacheProperties.class,
        AgentLoopProperties.class,
        AgentChatProperties.class,
        AgentLlmProperties.class,
        AgentIntentProperties.class,
        AgentRagProperties.class,
        AgentTraceProperties.class,
        JwtProperties.class,
        WorkOrderMqProperties.class
})
public class AgentApplication {

    /**
     * 应用程序主入口。
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        SpringApplication.run(AgentApplication.class, args);
    }
}
