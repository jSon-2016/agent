package com.example.agent.memory;

/**
 * Redis 持久化的对话消息简化结构。
 * <p>
 * 避免 Spring AI {@link org.springframework.ai.chat.messages.Message} 多态序列化问题，
 * 仅保存消息类型名与文本内容，读写时与具体 Message 子类互转。
 * </p>
 *
 * @param type    消息类型枚举名（USER、ASSISTANT、SYSTEM 等）
 * @param content 消息文本内容
 */
public record StoredChatMessage(String type, String content) {
}
