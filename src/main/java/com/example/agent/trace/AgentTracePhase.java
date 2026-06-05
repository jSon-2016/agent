package com.example.agent.trace;

/**
 * Agent 单步追踪阶段。
 */
public enum AgentTracePhase {
    RUN_START,
    INTENT,
    PLAN,
    TOOL,
    EXECUTE,
    REFLECT,
    RUN_END
}
