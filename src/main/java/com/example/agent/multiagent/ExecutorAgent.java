package com.example.agent.multiagent;

import com.example.agent.agent.AgentPlan;
import com.example.agent.agent.AgentPrompts;
import com.example.agent.config.LlmChatOptionsFactory;
import com.example.agent.tools.AgentTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.stereotype.Component;

import static com.example.agent.multiagent.MultiAgentMemoryHelper.blankToNone;

/**
 * 执行 Agent：按 Planner 计划调用 Tools 并生成回复草稿。
 */
@Component
public class ExecutorAgent implements CollaborativeAgent {

    private final ChatClient chatClient;
    private final AgentTools agentTools;
    private final LlmChatOptionsFactory llmChatOptionsFactory;

    public ExecutorAgent(ChatClient chatClient,
                         AgentTools agentTools,
                         LlmChatOptionsFactory llmChatOptionsFactory) {
        this.chatClient = chatClient;
        this.agentTools = agentTools;
        this.llmChatOptionsFactory = llmChatOptionsFactory;
    }

    @Override
    public AgentRole role() {
        return AgentRole.EXECUTOR;
    }

    @Override
    public AgentMessage handle(AgentContext ctx) {
        AgentPlan plan = ctx.plan();
        String policyExtra = ctx.policyQuestion() ? """

                【政策类问题 · 必须遵守】
                已预检索知识库原文如下，你的回复只能基于此（可先调用 searchKnowledge 核对）：
                %s
                禁止添加原文没有的「联系客服」「支付成功后」等表述。
                """.formatted(ctx.knowledgeBlock()) : "";

        String toolExtra = ctx.toolTask() ? """

                【查单/工单 · 必须遵守】
                必须调用 queryOrder 或 createWorkOrder，以工具返回的订单/工单数据作答。
                禁止用 searchKnowledge 的通用物流 FAQ（如「请提供订单号查看物流」）替代真实查单结果。
                """ : "";

        String system = AgentPrompts.EXECUTOR_SYSTEM + policyExtra + toolExtra + """

                【当前计划】
                目标：%s
                步骤：%s
                成功标准：%s

                【工作记忆】
                %s
                """.formatted(
                plan.goal(),
                String.join("；", plan.steps()),
                plan.successCriteria(),
                blankToNone(ctx.workingMemory()));

        int iteration = ctx.iteration();
        String userPrompt = iteration == 1
                ? ctx.userMessage()
                : ctx.toolTask()
                ? "反思认为上一轮不准确。请重新调用 queryOrder/createWorkOrder 并仅依据工具返回作答：\n" + ctx.userMessage()
                : "反思认为上一轮不准确。请仅依据知识库原文重新回答：\n" + ctx.userMessage();

        String response = chatClient.prompt()
                .system(system)
                .user(userPrompt)
                .options(llmChatOptionsFactory.executeOptions())
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, ctx.conversationId()))
                .tools(agentTools)
                .call()
                .content();
        return new AgentMessage(AgentRole.EXECUTOR, AgentMessage.MessageType.EXECUTE, response);
    }
}
