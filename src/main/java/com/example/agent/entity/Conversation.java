package com.example.agent.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户会话元数据，映射 {@code t_conversation}。
 * <p>
 * {@code conversationId} 为服务端签发的 UUID，作为 ChatMemory / Trace 的全局唯一键。
 * </p>
 */
@Data
@Entity
@Table(name = "t_conversation", indexes = {
        @Index(name = "idx_conv_user_updated", columnList = "user_id,updated_at")
})
public class Conversation {

    @Id
    @Column(name = "conversation_id", length = 36, nullable = false)
    private String conversationId;

    @Column(name = "user_id", length = 64, nullable = false)
    private String userId;

    @Column(length = 128)
    private String title;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
