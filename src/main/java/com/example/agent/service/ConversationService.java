package com.example.agent.service;

import com.example.agent.dto.ConversationListResponse;
import com.example.agent.dto.ConversationSummary;
import com.example.agent.entity.Conversation;
import com.example.agent.repository.ConversationRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 生产级会话：服务端 UUID、DB 元数据、归属校验。
 */
@Service
public class ConversationService {

    private final ConversationRepository conversationRepository;

    public ConversationService(ConversationRepository conversationRepository) {
        this.conversationRepository = conversationRepository;
    }

    @Transactional
    public ConversationSummary create(String userId, String title) {
        LocalDateTime now = LocalDateTime.now();
        Conversation c = new Conversation();
        c.setConversationId(UUID.randomUUID().toString());
        c.setUserId(userId);
        c.setTitle(StringUtils.hasText(title) ? title.trim() : "新会话");
        c.setCreatedAt(now);
        c.setUpdatedAt(now);
        conversationRepository.save(c);
        return ConversationSummary.from(c);
    }

    public ConversationListResponse listForUser(String userId) {
        List<ConversationSummary> items = conversationRepository.findByUserIdOrderByUpdatedAtDesc(userId)
                .stream()
                .map(ConversationSummary::from)
                .toList();
        ConversationListResponse resp = new ConversationListResponse();
        resp.setConversations(items);
        return resp;
    }

    /**
     * 返回最近更新的会话；若无则创建「默认会话」。
     */
    @Transactional
    public ConversationSummary getOrCreateCurrent(String userId) {
        return conversationRepository.findByUserIdOrderByUpdatedAtDesc(userId).stream()
                .findFirst()
                .map(ConversationSummary::from)
                .orElseGet(() -> create(userId, "默认会话"));
    }

    /**
     * 校验会话存在且属于当前用户，返回 conversationId。
     */
    public String requireOwned(String userId, String conversationId) {
        if (!StringUtils.hasText(conversationId)) {
            throw new IllegalArgumentException("conversationId 不能为空，请先 POST /api/agent/conversations 创建会话");
        }
        return conversationRepository.findByConversationIdAndUserId(conversationId.trim(), userId)
                .orElseThrow(() -> new AccessDeniedException("会话不存在或无权访问: " + conversationId))
                .getConversationId();
    }

    @Transactional
    public void touch(String conversationId) {
        conversationRepository.findById(conversationId).ifPresent(c -> {
            c.setUpdatedAt(LocalDateTime.now());
            conversationRepository.save(c);
        });
    }
}
