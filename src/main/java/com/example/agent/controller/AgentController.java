package com.example.agent.controller;

import com.example.agent.config.AgentLoopProperties;
import com.example.agent.dto.AgentModeResponse;
import com.example.agent.dto.AgentResponse;
import com.example.agent.dto.ChatRequest;
import com.example.agent.security.SecurityUtils;
import com.example.agent.service.AgentChatStreamService;
import com.example.agent.service.ConversationService;
import com.example.agent.service.QwenChatService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

/**
 * 智能体 REST 控制器。
 * <p>
 * 提供对话聊天、思考模式查询及会话记忆清理等 HTTP 接口，
 * 需登录接口通过 JWT {@code Authorization: Bearer} 识别用户。
 * </p>
 */
@RestController
@RequestMapping("/api/agent")
public class AgentController {

    /** 通义千问对话服务，负责调用大模型并管理工具调用 */
    @Autowired
    private QwenChatService qwenChatService;

    @Autowired
    private AgentChatStreamService agentChatStreamService;

    /** 生产级会话：UUID 归属校验 */
    @Autowired
    private ConversationService conversationService;

    /** Agent 循环相关配置，如是否默认开启思考模式 */
    @Autowired
    private AgentLoopProperties agentLoopProperties;

    /**
     * 查询服务端默认思考模式配置。
     * <p>供前端初始化时展示当前是否启用 Agent 思考循环。</p>
     *
     * @return 包含 {@code thinkModeEnabled} 标志的响应体
     */
    @GetMapping("/mode")
    public AgentModeResponse mode() {
        return AgentModeResponse.of(agentLoopProperties.isEnabled());
    }

    /**
     * 发送聊天消息并获取 Agent 回复。
     * <p>
     * 根据 {@code thinkMode} 决定是否启用 ReAct 思考循环；
     * {@code conversationId} 须为服务端签发的 UUID 且属于当前用户。
     * </p>
     *
     * @param request 聊天请求，包含 message、conversationId、thinkMode 等字段
     * @return 包含模型回复文本的成功响应
     */
    @PostMapping("/chat")
    public AgentResponse chat(@RequestBody ChatRequest request) {
        String userId = requireCurrentUserId(request.getUserId());
        String conversationId = conversationService.requireOwned(userId, request.getConversationId());
        conversationService.touch(conversationId);
        // 仅当客户端显式传入 true 时启用思考模式
        boolean thinkMode = Boolean.TRUE.equals(request.getThinkMode());
        String reply = qwenChatService.chat(request.getMessage(), conversationId, thinkMode);
        return AgentResponse.success(reply);
    }

    /**
     * 流式对话（SSE），类似豆包逐字输出；LLM 路径为模型真流式，FAQ/思考模式为分块推送。
     */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> chatStream(@RequestBody ChatRequest request) {
        String userId = requireCurrentUserId(request.getUserId());
        String conversationId = conversationService.requireOwned(userId, request.getConversationId());
        conversationService.touch(conversationId);
        boolean thinkMode = Boolean.TRUE.equals(request.getThinkMode());
        return agentChatStreamService.streamChat(request.getMessage(), conversationId, thinkMode);
    }

    /**
     * 校验并返回当前登录用户 ID。
     * <p>
     * 从 Security 上下文读取 JWT 认证结果；
     * 若请求体携带 userId，则必须与 token 中的身份一致，防止越权。
     * </p>
     *
     * @param bodyUserId 请求体中的 userId，可为空
     * @return 当前已认证用户的 userId
     * @throws AccessDeniedException 未登录或 userId 不一致时抛出
     */
    private static String requireCurrentUserId(String bodyUserId) {
        String current = SecurityUtils.getCurrentUserId();
        if (!StringUtils.hasText(current)) {
            throw new AccessDeniedException("未登录，请先 POST /api/auth/login 获取 JWT");
        }
        // 请求体 userId 与认证身份不一致时拒绝访问
        if (StringUtils.hasText(bodyUserId) && !bodyUserId.trim().equals(current)) {
            throw new AccessDeniedException("请求体 userId 与 JWT 身份不一致");
        }
        return current;
    }
}
