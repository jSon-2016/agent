package com.example.agent.multiagent;

/**
 * 可协作 Agent 统一接口：各角色独立实现，由 Supervisor 编排调用。
 */
public interface CollaborativeAgent {

    AgentRole role();

    AgentMessage handle(AgentContext ctx);
}
