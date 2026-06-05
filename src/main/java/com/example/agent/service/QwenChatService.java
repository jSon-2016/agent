package com.example.agent.service;

import com.example.agent.config.AgentChatProperties;
import com.example.agent.config.LlmChatOptionsFactory;
import com.example.agent.tools.AgentTools;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 通义千问对话服务（统一入口）。
 * <p>
 * 根据 thinkMode 与配置路由至：思考模式（ReflectiveAgent）、知识库快车道、或直接大模型+工具对话。
 * 集成 Resilience4j 重试与降级。
 * </p>
 */
@Service
public class QwenChatService {

    /** 日志记录器 */
    private static final Logger log = LoggerFactory.getLogger(QwenChatService.class);

    /** 大模型对话客户端 */
    @Autowired
    private ChatClient chatClient;
    /** Agent 工具集 */
    @Autowired
    private AgentTools agentTools;
    /** 相似问题 Redis 缓存服务 */
    @Autowired
    private RepeatedQuestionCacheService questionCacheService;
    /** 反思式 Agent 服务（思考模式） */
    @Autowired
    private ReflectiveAgentService reflectiveAgentService;
    /** 对话相关配置（快车道开关等） */
    @Autowired
    private AgentChatProperties chatProperties;
    /** 知识库快车道服务 */
    @Autowired
    private KnowledgeFastPathService knowledgeFastPathService;
    /** 意图检测器，判断是否需要工具 */
    @Autowired
    private ChatIntentDetector chatIntentDetector;
    @Autowired
    private AgentTraceService agentTraceService;
    @Autowired
    private StrictKnowledgeAnswerService strictKnowledgeAnswerService;
    @Autowired
    private LlmChatOptionsFactory llmChatOptionsFactory;

    /**
     * 用户对话主入口，按模式与配置选择处理路径。
     *
     * @param userMessage    用户输入
     * @param conversationId 会话标识
     * @param thinkMode      是否开启思考模式（Agent 循环）
     * @return 助手回复文本
     */
    @Retry(name = "chatRetry", fallbackMethod = "fallbackChat")
    public String chat(String userMessage, String conversationId, boolean thinkMode) {
        long start = System.currentTimeMillis();

        agentTraceService.beginRun(conversationId, userMessage, thinkMode);
        var intentResult = chatIntentDetector.classifyDetailed(userMessage);
        agentTraceService.recordIntent(intentResult);

        // 严格准确：政策/FAQ 只出知识库原文，未命中不猜
        var strict = strictKnowledgeAnswerService.tryAnswerStrict(userMessage, conversationId);
        if (strict.isPresent()) {
            log.info("对话 strict-knowledge intent={} {}ms", intentResult.intent(), System.currentTimeMillis() - start);
            agentTraceService.endRun("strict-knowledge", strict.get());
            return strict.get();
        }

        // 思考模式：走规划-执行-反思 Agent 循环
        if (thinkMode) {
            String reply = reflectiveAgentService.chat(userMessage, conversationId);
            log.info("对话 thinkMode=on reflective intent={} {}ms", intentResult.intent(), System.currentTimeMillis() - start);
            return reply;
        }

        // 快车道：知识库直出（strict 关闭时的加速路径）
        if (chatProperties.isFastKnowledgeEnabled() && !intentResult.needsTools()) {
            var fast = knowledgeFastPathService.tryAnswer(userMessage, conversationId);
            if (fast.isPresent()) {
                log.info("对话 thinkMode=off fast-knowledge intent={} {}ms", intentResult.intent(), System.currentTimeMillis() - start);
                agentTraceService.endRun("fast-knowledge", fast.get());
                return fast.get();
            }
        }

        String reply = directChat(userMessage, conversationId);
        log.info("对话 thinkMode=off direct intent={} {}ms", intentResult.intent(), System.currentTimeMillis() - start);
        return reply;
    }

    /**
     * 直接大模型对话：先查相似问题缓存，未命中则调用 ChatClient+工具。
     *
     * @param userMessage    用户输入
     * @param conversationId 会话标识
     * @return 模型回复
     */
    private String directChat(String userMessage, String conversationId) {
        if (StringUtils.hasText(userMessage) && !chatProperties.isStrictKnowledgeAccuracy()) {
            var cached = questionCacheService.getChatAnswer(userMessage);
            if (cached.isPresent()) {
                agentTraceService.endRun("chat-cache", cached.get());
                return cached.get();
            }
        }
        agentTraceService.beginRun(conversationId, userMessage, false);
        try {
            String reply = chatClient.prompt()
                    .user(userMessage)
                    .options(llmChatOptionsFactory.chatOptions())
                    .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                    .tools(agentTools)
                    .call()
                    .content();
            if (StringUtils.hasText(userMessage) && StringUtils.hasText(reply)
                    && !chatProperties.isStrictKnowledgeAccuracy()) {
                questionCacheService.putChatAnswer(userMessage, reply);
            }
            agentTraceService.endRun("ok", reply);
            return reply;
        } catch (RuntimeException e) {
            agentTraceService.endRun("error", e.getMessage());
            throw e;
        }
    }

    /**
     * 重试耗尽后的降级方法（Resilience4j fallback）。
     *
     * @param userMessage    用户输入
     * @param conversationId 会话标识
     * @param thinkMode      思考模式标志
     * @param t              触发降级的异常
     * @return 友好错误提示
     */
    public String fallbackChat(String userMessage, String conversationId, boolean thinkMode, Throwable t) {
        return "抱歉，AI服务暂时不可用，请稍后重试。错误：" + t.getMessage();
    }
}
