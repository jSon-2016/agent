package com.example.agent.service;

import com.example.agent.multiagent.SupervisorOrchestrator;
import org.springframework.stereotype.Service;

/**
 * 反思式智能体服务（思考模式入口）。
 * <p>
 * 委托 {@link SupervisorOrchestrator} 执行 Planner / Executor / Reflector 多 Agent 协作循环。
 * </p>
 */
@Service
public class ReflectiveAgentService {

    private final SupervisorOrchestrator supervisorOrchestrator;
    private final AgentTraceService agentTraceService;

    public ReflectiveAgentService(SupervisorOrchestrator supervisorOrchestrator,
                                  AgentTraceService agentTraceService) {
        this.supervisorOrchestrator = supervisorOrchestrator;
        this.agentTraceService = agentTraceService;
    }

    /**
     * 思考模式主入口：Supervisor 编排多 Agent 协作并返回最终答复。
     */
    public String chat(String userMessage, String conversationId) {
        agentTraceService.beginRun(conversationId, userMessage, true);
        try {
            return supervisorOrchestrator.run(userMessage, conversationId);
        } catch (RuntimeException e) {
            agentTraceService.endRun("error", e.getMessage());
            throw e;
        }
    }
}
