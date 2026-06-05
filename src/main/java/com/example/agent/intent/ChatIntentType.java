package com.example.agent.intent;

/**
 * 用户消息路由意图：FAQ 走知识库/严格准确，TOOL 走查单/工单等 Agent 工具。
 */
public enum ChatIntentType {
    FAQ,
    TOOL;

    public boolean needsTools() {
        return this == TOOL;
    }

    public static ChatIntentType fromLabel(String label) {
        if (label == null) {
            return FAQ;
        }
        String normalized = label.trim().toUpperCase();
        if ("TOOL".equals(normalized) || "TOOLS".equals(normalized) || "ACTION".equals(normalized)) {
            return TOOL;
        }
        return FAQ;
    }
}
