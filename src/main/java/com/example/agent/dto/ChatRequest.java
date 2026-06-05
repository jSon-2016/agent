package com.example.agent.dto;

import lombok.Data;

/**
 * 对话请求 DTO。
 * <p>
 * 客户端发起 Agent 对话时提交的请求体，包含用户标识、会话 ID、消息内容及运行模式。
 * </p>
 */
@Data
public class ChatRequest {

    /** 用户 ID，用于权限校验与对话记忆隔离 */
    private String userId;

    /** 服务端签发的会话 UUID，须先 POST /api/agent/conversations 创建 */
    private String conversationId;

    /** 用户输入的消息内容 */
    private String message;

    /**
     * 运行模式标志。
     * {@code true}=规划-反思闭环；{@code false}=快车道（知识库直出 + 单次 LLM）。默认 false。
     */
    private Boolean thinkMode;
}
