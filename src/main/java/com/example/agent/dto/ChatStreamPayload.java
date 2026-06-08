package com.example.agent.dto;

/**
 * SSE 流式对话事件（JSON 放在 data 字段）。
 *
 * @param type    meta | delta | done | error
 * @param path    路由路径，如 strict-knowledge、direct、reflective
 * @param content meta/error 文案或 delta 文本片段
 */
public record ChatStreamPayload(String type, String path, String content) {
}
