package com.example.agent.multiagent;

import com.example.agent.agent.AgentJsonParser;
import com.example.agent.agent.AgentPlan;
import com.example.agent.agent.AgentPrompts;
import com.example.agent.config.LlmChatOptionsFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.stereotype.Component;

import static com.example.agent.multiagent.MultiAgentMemoryHelper.blankToNone;

/**
 * 规划 Agent：根据用户问题与工作记忆输出 JSON 计划，不调工具。
 */
@Component
public class PlannerAgent implements CollaborativeAgent {

    private final ChatClient chatClient;
    private final LlmChatOptionsFactory llmChatOptionsFactory;

    public PlannerAgent(ChatClient chatClient, LlmChatOptionsFactory llmChatOptionsFactory) {
        this.chatClient = chatClient;
        this.llmChatOptionsFactory = llmChatOptionsFactory;
    }

    @Override
    public AgentRole role() {
        return AgentRole.PLANNER;
    }

    @Override
    public AgentMessage handle(AgentContext ctx) {
        String userPrompt = ctx.toolTask() ? """
                【用户问题】
                %s

                【历史工作记忆】
                %s

                【任务类型】查单/工单/工具类（必须调用 queryOrder 或 createWorkOrder，不要用 searchKnowledge FAQ 代替）
                """.formatted(ctx.userMessage(), blankToNone(ctx.priorMemory()))
                : """
                【用户问题】
                %s

                【历史工作记忆】
                %s

                【预检索知识库（供规划参考）】
                %s
                """.formatted(ctx.userMessage(), blankToNone(ctx.priorMemory()), ctx.knowledgeBlock());

        String raw = chatClient.prompt()
                .system(AgentPrompts.PLANNER_SYSTEM)
                .user(userPrompt)
                .options(llmChatOptionsFactory.planOptions())
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, ctx.conversationId()))
                .call()
                .content();
        AgentPlan plan = AgentJsonParser.parsePlan(raw);
        return new AgentMessage(AgentRole.PLANNER, AgentMessage.MessageType.PLAN, plan);
    }
}
