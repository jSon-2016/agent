package com.example.agent.multiagent;

import com.example.agent.agent.AgentJsonParser;
import com.example.agent.agent.AgentPlan;
import com.example.agent.agent.AgentPrompts;
import com.example.agent.agent.AgentReflection;
import com.example.agent.config.LlmChatOptionsFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.stereotype.Component;

import static com.example.agent.multiagent.MultiAgentMemoryHelper.blankToNone;

/**
 * 反思 Agent：评估 Executor 回复是否达标，输出 JSON；不调工具。
 */
@Component
public class ReflectorAgent implements CollaborativeAgent {

    private final ChatClient chatClient;
    private final LlmChatOptionsFactory llmChatOptionsFactory;

    public ReflectorAgent(ChatClient chatClient, LlmChatOptionsFactory llmChatOptionsFactory) {
        this.chatClient = chatClient;
        this.llmChatOptionsFactory = llmChatOptionsFactory;
    }

    @Override
    public AgentRole role() {
        return AgentRole.REFLECTOR;
    }

    @Override
    public AgentMessage handle(AgentContext ctx) {
        AgentPlan plan = ctx.plan();
        String reflectSystem = ctx.toolTask()
                ? AgentPrompts.REFLECTOR_TOOL_SYSTEM
                : AgentPrompts.REFLECTOR_POLICY_SYSTEM;

        String userPrompt = ctx.toolTask() ? """
                【用户问题】
                %s

                【计划目标】%s
                【成功标准】%s

                【工具执行结果（评估依据，以 queryOrder/createWorkOrder 返回为准）】
                %s

                【本轮回复草稿】
                %s
                """.formatted(
                ctx.userMessage(),
                plan.goal(),
                plan.successCriteria(),
                blankToNone(ctx.workingMemory()),
                blankToNone(ctx.lastResponse()))
                : """
                【用户问题】
                %s

                【计划目标】%s
                【成功标准】%s

                【知识库原文（评估依据）】
                %s

                【工作记忆与工具结果】
                %s

                【本轮回复草稿】
                %s
                """.formatted(
                ctx.userMessage(),
                plan.goal(),
                plan.successCriteria(),
                ctx.knowledgeBlock(),
                blankToNone(ctx.workingMemory()),
                blankToNone(ctx.lastResponse()));

        String raw = chatClient.prompt()
                .system(reflectSystem)
                .user(userPrompt)
                .options(llmChatOptionsFactory.reflectOptions())
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, ctx.conversationId()))
                .call()
                .content();
        AgentReflection reflection = AgentJsonParser.parseReflection(raw);
        return new AgentMessage(AgentRole.REFLECTOR, AgentMessage.MessageType.REFLECT, reflection);
    }
}
