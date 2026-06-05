package com.example.agent.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Agent 链路追踪记录，映射 t_agent_trace。
 */
@Data
@Entity
@Table(name = "t_agent_trace", indexes = {
        @Index(name = "idx_trace_id", columnList = "trace_id"),
        @Index(name = "idx_conv_created", columnList = "conversation_id,created_at")
})
public class AgentTraceRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "trace_id", nullable = false, length = 64)
    private String traceId;

    @Column(name = "conversation_id", length = 128)
    private String conversationId;

    @Column(name = "user_id", length = 64)
    private String userId;

    @Column(name = "iteration")
    private Integer iteration;

    @Column(name = "phase", nullable = false, length = 32)
    private String phase;

    @Column(name = "tool_name", length = 64)
    private String toolName;

    @Column(name = "payload", columnDefinition = "TEXT")
    private String payload;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
