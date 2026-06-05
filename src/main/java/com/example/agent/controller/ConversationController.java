package com.example.agent.controller;

import com.example.agent.agent.AgentWorkingMemoryStore;
import com.example.agent.dto.AgentResponse;
import com.example.agent.dto.ConversationListResponse;
import com.example.agent.dto.ConversationSummary;
import com.example.agent.dto.CreateConversationRequest;
import com.example.agent.security.SecurityUtils;
import com.example.agent.service.ConversationService;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 会话管理：服务端 UUID、列表、归属校验（生产级）。
 */
@RestController
@RequestMapping("/api/agent/conversations")
public class ConversationController {

    private final ConversationService conversationService;
    private final ChatMemory chatMemory;
    private final AgentWorkingMemoryStore agentWorkingMemoryStore;

    public ConversationController(ConversationService conversationService,
                                  ChatMemory chatMemory,
                                  AgentWorkingMemoryStore agentWorkingMemoryStore) {
        this.conversationService = conversationService;
        this.chatMemory = chatMemory;
        this.agentWorkingMemoryStore = agentWorkingMemoryStore;
    }

    /** 创建新会话，返回 UUID conversationId */
    @PostMapping
    public ConversationSummary create(@RequestBody(required = false) CreateConversationRequest request) {
        String userId = requireCurrentUserId();
        String title = request != null ? request.getTitle() : null;
        return conversationService.create(userId, title);
    }

    /** 当前用户的会话列表（按最近活跃排序） */
    @GetMapping
    public ConversationListResponse list() {
        return conversationService.listForUser(requireCurrentUserId());
    }

    /** 最近活跃会话；若无则自动创建默认会话 */
    @GetMapping("/current")
    public ConversationSummary current() {
        return conversationService.getOrCreateCurrent(requireCurrentUserId());
    }

    /** 清空指定会话的 ChatMemory 与工作记忆 */
    @DeleteMapping("/{conversationId}/memory")
    public AgentResponse clearMemory(@PathVariable String conversationId) {
        String userId = requireCurrentUserId();
        String owned = conversationService.requireOwned(userId, conversationId);
        chatMemory.clear(owned);
        agentWorkingMemoryStore.clear(owned);
        return AgentResponse.success("已清空会话记忆: " + owned);
    }

    private static String requireCurrentUserId() {
        String current = SecurityUtils.getCurrentUserId();
        if (!StringUtils.hasText(current)) {
            throw new AccessDeniedException("未登录，请先 POST /api/auth/login 获取 JWT");
        }
        return current;
    }
}
