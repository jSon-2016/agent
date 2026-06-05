package com.example.agent.dto;

import com.example.agent.entity.Conversation;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ConversationSummary {
    private int code = 200;
    private String conversationId;
    private String userId;
    private String title;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static ConversationSummary from(Conversation c) {
        ConversationSummary s = new ConversationSummary();
        s.conversationId = c.getConversationId();
        s.userId = c.getUserId();
        s.title = c.getTitle();
        s.createdAt = c.getCreatedAt();
        s.updatedAt = c.getUpdatedAt();
        return s;
    }
}
