package com.example.agent.multiagent;

/**
 * Agent 间传递的消息。
 *
 * @param from    发送方角色
 * @param type    消息类型
 * @param content 载荷（AgentPlan / String / AgentReflection）
 */
public record AgentMessage(AgentRole from, MessageType type, Object content) {

    public enum MessageType {
        PLAN,
        EXECUTE,
        REFLECT
    }

    @SuppressWarnings("unchecked")
    public <T> T contentAs(Class<T> type) {
        return (T) content;
    }
}
