package com.example.agent.multiagent;

import com.example.agent.agent.AgentPlan;
import com.example.agent.agent.AgentReflection;
import com.example.agent.agent.AgentWorkingMemoryStore;
import com.example.agent.config.AgentLoopProperties;
import com.example.agent.dto.KnowledgeHit;
import com.example.agent.rag.RagMetricsContext;
import com.example.agent.rag.RagRetrievalSource;
import com.example.agent.service.AgentTraceService;
import com.example.agent.service.ChatIntentDetector;
import com.example.agent.service.KnowledgeAnswerGrounding;
import com.example.agent.service.KnowledgeReplyFormatter;
import com.example.agent.service.RAGService;
import com.example.agent.service.ToolAnswerGrounding;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

import static com.example.agent.multiagent.MultiAgentMemoryHelper.appendSection;
import static com.example.agent.multiagent.MultiAgentMemoryHelper.buildInitialMemory;
import static com.example.agent.multiagent.MultiAgentMemoryHelper.persistMemory;

/**
 * Supervisor：编排 Planner → Executor → Reflector 多 Agent 协作循环。
 */
@Service
public class SupervisorOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(SupervisorOrchestrator.class);

    private final PlannerAgent plannerAgent;
    private final ExecutorAgent executorAgent;
    private final ReflectorAgent reflectorAgent;
    private final AgentLoopProperties loopProperties;
    private final AgentWorkingMemoryStore workingMemoryStore;
    private final RAGService ragService;
    private final KnowledgeReplyFormatter knowledgeReplyFormatter;
    private final KnowledgeAnswerGrounding knowledgeGrounding;
    private final ToolAnswerGrounding toolAnswerGrounding;
    private final ChatIntentDetector chatIntentDetector;
    private final AgentTraceService agentTraceService;

    public SupervisorOrchestrator(PlannerAgent plannerAgent,
                                  ExecutorAgent executorAgent,
                                  ReflectorAgent reflectorAgent,
                                  AgentLoopProperties loopProperties,
                                  AgentWorkingMemoryStore workingMemoryStore,
                                  RAGService ragService,
                                  KnowledgeReplyFormatter knowledgeReplyFormatter,
                                  KnowledgeAnswerGrounding knowledgeGrounding,
                                  ToolAnswerGrounding toolAnswerGrounding,
                                  ChatIntentDetector chatIntentDetector,
                                  AgentTraceService agentTraceService) {
        this.plannerAgent = plannerAgent;
        this.executorAgent = executorAgent;
        this.reflectorAgent = reflectorAgent;
        this.loopProperties = loopProperties;
        this.workingMemoryStore = workingMemoryStore;
        this.ragService = ragService;
        this.knowledgeReplyFormatter = knowledgeReplyFormatter;
        this.knowledgeGrounding = knowledgeGrounding;
        this.toolAnswerGrounding = toolAnswerGrounding;
        this.chatIntentDetector = chatIntentDetector;
        this.agentTraceService = agentTraceService;
    }

    /**
     * 多 Agent 协作主流程，等价于原 ReflectiveAgentService 思考模式循环。
     */
    public String run(String userMessage, String conversationId) {
        boolean toolTask = chatIntentDetector.needsTools(userMessage);
        List<KnowledgeHit> knowledgeHits = toolTask ? List.of() : prefetchKnowledge(userMessage);
        String knowledgeBlock = MultiAgentMemoryHelper.formatKnowledgeBlock(knowledgeHits);
        boolean policyQuestion = !toolTask && !knowledgeHits.isEmpty();

        String priorMemory = workingMemoryStore.load(conversationId);
        AgentContext ctx = new AgentContext(
                userMessage, conversationId, toolTask, policyQuestion, knowledgeHits, knowledgeBlock, priorMemory);

        long planStart = System.currentTimeMillis();
        AgentMessage planMsg = plannerAgent.handle(ctx);
        AgentPlan plan = planMsg.contentAs(AgentPlan.class);
        ctx.setPlan(plan);
        agentTraceService.recordPlan(plan, System.currentTimeMillis() - planStart);
        log.info("Multi-Agent 规划: goal={}, toolTask={}, policyQuestion={}, knowledgeHits={}",
                plan.goal(), toolTask, policyQuestion, knowledgeHits.size());

        ctx.setWorkingMemory(buildInitialMemory(priorMemory, plan, knowledgeBlock, toolTask));
        String lastResponse = "";
        AgentReflection lastReflection = null;

        int maxIter = Math.max(1, loopProperties.getMaxIterations());
        for (int iteration = 1; iteration <= maxIter; iteration++) {
            ctx.setIteration(iteration);
            agentTraceService.setIteration(iteration);

            long execStart = System.currentTimeMillis();
            AgentMessage execMsg = executorAgent.handle(ctx);
            lastResponse = execMsg.contentAs(String.class);
            ctx.setLastResponse(lastResponse);
            agentTraceService.recordExecute(iteration, lastResponse, System.currentTimeMillis() - execStart);
            ctx.setWorkingMemory(appendSection(ctx.workingMemory(), "第" + iteration + "轮执行结果", lastResponse));

            long reflectStart = System.currentTimeMillis();
            AgentMessage reflectMsg = reflectorAgent.handle(ctx);
            lastReflection = reflectMsg.contentAs(AgentReflection.class);
            ctx.setLastReflection(lastReflection);
            agentTraceService.recordReflect(iteration, lastReflection, System.currentTimeMillis() - reflectStart);
            log.info("Multi-Agent 反思 第{}轮: satisfied={}, reason={}",
                    iteration, lastReflection.satisfied(), lastReflection.reason());

            String candidate = pickCandidateAnswer(lastReflection, lastResponse, toolTask, userMessage);
            if (shouldAcceptAnswer(lastReflection, candidate, toolTask, policyQuestion, knowledgeHits, userMessage, ctx.workingMemory())) {
                persistMemory(workingMemoryStore, conversationId, plan, ctx.workingMemory(), lastReflection, candidate);
                agentTraceService.endRun("ok", candidate);
                return candidate;
            }

            if (policyQuestion && knowledgeGrounding.looksLikeHallucinatedPolicyAnswer(candidate, knowledgeHits)) {
                log.warn("检测到编造回复，将重试或回退知识库原文");
            }
            if (toolTask && toolAnswerGrounding.looksLikeGenericLogisticsFaq(candidate)) {
                log.warn("查单/工单任务检测到 FAQ 替代工具结果，将重试");
            }

            if (StringUtils.hasText(lastReflection.revisedPlan())) {
                plan = new AgentPlan(
                        plan.goal(),
                        List.of(lastReflection.revisedPlan().split("[;；\\n]")),
                        plan.successCriteria());
                ctx.setPlan(plan);
                ctx.setWorkingMemory(appendSection(ctx.workingMemory(), "反思调整计划", lastReflection.revisedPlan()));
            } else {
                ctx.setWorkingMemory(appendSection(ctx.workingMemory(), "反思结论", lastReflection.reason()));
            }
        }

        if (!knowledgeHits.isEmpty() && policyQuestion) {
            String grounded = knowledgeReplyFormatter.format(knowledgeHits);
            log.info("Multi-Agent 回退知识库原文作答");
            persistMemory(workingMemoryStore, conversationId, plan, ctx.workingMemory(), lastReflection, grounded);
            agentTraceService.endRun("fallback-knowledge", grounded);
            return grounded;
        }

        if (toolTask && StringUtils.hasText(lastResponse) && toolAnswerGrounding.looksLikeToolAnswer(lastResponse)) {
            log.info("Multi-Agent 回退工具执行结果");
            persistMemory(workingMemoryStore, conversationId, plan, ctx.workingMemory(), lastReflection, lastResponse);
            agentTraceService.endRun("fallback-tool", lastResponse);
            return lastResponse;
        }

        String fallback = StringUtils.hasText(lastResponse)
                ? lastResponse
                : "抱歉，暂时无法完成您的请求，请稍后重试或联系人工客服。";
        if (lastReflection != null) {
            persistMemory(workingMemoryStore, conversationId, plan, ctx.workingMemory(), lastReflection, fallback);
        }
        agentTraceService.endRun("fallback", fallback);
        return fallback;
    }

    private List<KnowledgeHit> prefetchKnowledge(String userMessage) {
        return RagMetricsContext.callWith(RagRetrievalSource.AGENT_PREFETCH,
                () -> ragService.searchHits(userMessage));
    }

    private String pickCandidateAnswer(AgentReflection reflection,
                                       String lastResponse,
                                       boolean toolTask,
                                       String userMessage) {
        if (toolTask && StringUtils.hasText(lastResponse)) {
            if (reflection != null && reflection.satisfied()
                    && StringUtils.hasText(reflection.finalAnswer())) {
                String finalAnswer = reflection.finalAnswer();
                if (!toolAnswerGrounding.looksLikeGenericLogisticsFaq(finalAnswer)
                        && toolAnswerGrounding.isConsistentWithToolTask(userMessage, finalAnswer, "")) {
                    return finalAnswer;
                }
            }
            return lastResponse;
        }
        if (reflection != null && StringUtils.hasText(reflection.finalAnswer())) {
            return reflection.finalAnswer();
        }
        return lastResponse;
    }

    private boolean shouldAcceptAnswer(AgentReflection reflection,
                                       String candidate,
                                       boolean toolTask,
                                       boolean policyQuestion,
                                       List<KnowledgeHit> knowledgeHits,
                                       String userMessage,
                                       String workingMemory) {
        if (reflection == null || !reflection.satisfied()) {
            return false;
        }
        if (toolTask) {
            return toolAnswerGrounding.isConsistentWithToolTask(userMessage, candidate, workingMemory);
        }
        if (!policyQuestion) {
            return true;
        }
        return knowledgeGrounding.isGroundedInKnowledge(candidate, knowledgeHits);
    }
}
