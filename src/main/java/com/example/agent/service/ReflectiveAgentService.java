package com.example.agent.service;

import com.example.agent.agent.AgentJsonParser;
import com.example.agent.agent.AgentPlan;
import com.example.agent.agent.AgentPrompts;
import com.example.agent.agent.AgentReflection;
import com.example.agent.agent.AgentWorkingMemoryStore;
import com.example.agent.config.AgentLoopProperties;
import com.example.agent.config.LlmChatOptionsFactory;
import com.example.agent.rag.RagMetricsContext;
import com.example.agent.rag.RagRetrievalSource;
import com.example.agent.dto.KnowledgeHit;
import com.example.agent.tools.AgentTools;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 反思式智能体服务。
 * <p>
 * 实现「思考模式」下的完整 Agent 循环：规划 → 预检索知识库 → 工具执行 → 反思评估；
 * 若反思未达标则根据修订计划重试，多轮仍不准确时回退为知识库原文作答。
 * </p>
 *
 * @author agent
 */
@Service
public class ReflectiveAgentService {

    /** 日志记录器 */
    private static final Logger log = LoggerFactory.getLogger(ReflectiveAgentService.class);

    /** 大模型对话客户端，用于规划、执行与反思阶段 */
    private final ChatClient chatClient;
    /** Agent 工具集（知识检索、订单查询、工单创建等） */
    private final AgentTools agentTools;
    /** Agent 循环配置（最大迭代次数等） */
    private final AgentLoopProperties loopProperties;
    /** 会话级工作记忆存储，跨轮次保留规划与执行摘要 */
    private final AgentWorkingMemoryStore workingMemoryStore;
    /** RAG 检索服务，用于预检索与工具侧知识查询 */
    private final RAGService ragService;
    /** 知识库命中结果的回复格式化器 */
    private final KnowledgeReplyFormatter knowledgeReplyFormatter;
    /** 回复与知识库原文的 grounding 校验器 */
    private final KnowledgeAnswerGrounding knowledgeGrounding;
    /** 查单/工单回复与工具结果校验 */
    private final ToolAnswerGrounding toolAnswerGrounding;
    /** 对话意图检测器，区分政策类问题与需工具的业务操作 */
    private final ChatIntentDetector chatIntentDetector;
    /** 链路追踪（plan / tool / reflect 日志与可选落库） */
    private final AgentTraceService agentTraceService;
    /** 大模型采样参数（temperature=0 等） */
    private final LlmChatOptionsFactory llmChatOptionsFactory;

    /**
     * 构造反思式智能体服务。
     *
     * @param chatClient               大模型对话客户端
     * @param agentTools               Agent 工具集
     * @param loopProperties           循环配置
     * @param workingMemoryStore       工作记忆存储
     * @param ragService               RAG 检索服务
     * @param knowledgeReplyFormatter  知识回复格式化器
     * @param knowledgeGrounding       grounding 校验器
     * @param toolAnswerGrounding      工具类答复校验器
     * @param chatIntentDetector       意图检测器
     * @param agentTraceService        链路追踪服务
     * @param llmChatOptionsFactory    大模型采样参数工厂
     */
    public ReflectiveAgentService(ChatClient chatClient,
                                  AgentTools agentTools,
                                  AgentLoopProperties loopProperties,
                                  AgentWorkingMemoryStore workingMemoryStore,
                                  RAGService ragService,
                                  KnowledgeReplyFormatter knowledgeReplyFormatter,
                                  KnowledgeAnswerGrounding knowledgeGrounding,
                                  ToolAnswerGrounding toolAnswerGrounding,
                                  ChatIntentDetector chatIntentDetector,
                                  AgentTraceService agentTraceService,
                                  LlmChatOptionsFactory llmChatOptionsFactory) {
        this.chatClient = chatClient;
        this.agentTools = agentTools;
        this.loopProperties = loopProperties;
        this.workingMemoryStore = workingMemoryStore;
        this.ragService = ragService;
        this.knowledgeReplyFormatter = knowledgeReplyFormatter;
        this.knowledgeGrounding = knowledgeGrounding;
        this.toolAnswerGrounding = toolAnswerGrounding;
        this.chatIntentDetector = chatIntentDetector;
        this.agentTraceService = agentTraceService;
        this.llmChatOptionsFactory = llmChatOptionsFactory;
    }

    /**
     * 思考模式主入口：执行规划-执行-反思循环并返回最终答复。
     *
     * @param userMessage    用户输入
     * @param conversationId 会话标识
     * @return 最终答复文本
     */
    public String chat(String userMessage, String conversationId) {
        agentTraceService.beginRun(conversationId, userMessage, true);
        try {
            return chatInternal(userMessage, conversationId);
        } catch (RuntimeException e) {
            agentTraceService.endRun("error", e.getMessage());
            throw e;
        }
    }

    private String chatInternal(String userMessage, String conversationId) {
        boolean toolTask = chatIntentDetector.needsTools(userMessage);
        // 查单/工单不预检索知识库，避免 reflect 误用 FAQ 覆盖工具结果
        List<KnowledgeHit> knowledgeHits = toolTask ? List.of() : prefetchKnowledge(userMessage);
        String knowledgeBlock = formatKnowledgeBlock(knowledgeHits);
        boolean policyQuestion = !toolTask && !knowledgeHits.isEmpty();

        String priorMemory = workingMemoryStore.load(conversationId);
        long planStart = System.currentTimeMillis();
        AgentPlan plan = plan(userMessage, priorMemory, knowledgeBlock, toolTask, conversationId);
        agentTraceService.recordPlan(plan, System.currentTimeMillis() - planStart);
        log.info("Agent 规划: goal={}, toolTask={}, policyQuestion={}, knowledgeHits={}",
                plan.goal(), toolTask, policyQuestion, knowledgeHits.size());

        String workingMemory = buildInitialMemory(priorMemory, plan, knowledgeBlock, toolTask);
        String lastResponse = "";
        AgentReflection lastReflection = null;

        int maxIter = Math.max(1, loopProperties.getMaxIterations());
        for (int iteration = 1; iteration <= maxIter; iteration++) {
            agentTraceService.setIteration(iteration);
            long execStart = System.currentTimeMillis();
            // 执行阶段：调用工具并生成回复草稿
            lastResponse = execute(userMessage, workingMemory, plan, knowledgeBlock, policyQuestion, toolTask, conversationId, iteration);
            agentTraceService.recordExecute(iteration, lastResponse, System.currentTimeMillis() - execStart);
            workingMemory = appendSection(workingMemory, "第" + iteration + "轮执行结果", lastResponse);

            long reflectStart = System.currentTimeMillis();
            lastReflection = reflect(userMessage, plan, workingMemory, knowledgeBlock, lastResponse, toolTask, conversationId);
            agentTraceService.recordReflect(iteration, lastReflection, System.currentTimeMillis() - reflectStart);
            log.info("Agent 反思 第{}轮: satisfied={}, reason={}",
                    iteration, lastReflection.satisfied(), lastReflection.reason());

            String candidate = pickCandidateAnswer(lastReflection, lastResponse, toolTask, userMessage);
            if (shouldAcceptAnswer(lastReflection, candidate, toolTask, policyQuestion, knowledgeHits, userMessage, workingMemory)) {
                persistMemory(conversationId, plan, workingMemory, lastReflection, candidate);
                agentTraceService.endRun("ok", candidate);
                return candidate;
            }

            if (policyQuestion && knowledgeGrounding.looksLikeHallucinatedPolicyAnswer(candidate, knowledgeHits)) {
                log.warn("检测到编造回复，将重试或回退知识库原文");
            }
            if (toolTask && toolAnswerGrounding.looksLikeGenericLogisticsFaq(candidate)) {
                log.warn("查单/工单任务检测到 FAQ 替代工具结果，将重试");
            }

            // 根据反思结果调整计划或追加反思结论到工作记忆
            if (StringUtils.hasText(lastReflection.revisedPlan())) {
                plan = new AgentPlan(
                        plan.goal(),
                        List.of(lastReflection.revisedPlan().split("[;；\\n]")),
                        plan.successCriteria());
                workingMemory = appendSection(workingMemory, "反思调整计划", lastReflection.revisedPlan());
            } else {
                workingMemory = appendSection(workingMemory, "反思结论", lastReflection.reason());
            }
        }

        // 政策类问题多轮未达标：回退知识库原文
        if (!knowledgeHits.isEmpty() && policyQuestion) {
            String grounded = knowledgeReplyFormatter.format(knowledgeHits);
            log.info("思考模式回退知识库原文作答");
            persistMemory(conversationId, plan, workingMemory, lastReflection, grounded);
            agentTraceService.endRun("fallback-knowledge", grounded);
            return grounded;
        }

        // 工具类任务：优先返回最后一次像查单/工单结果的执行回复，禁止回退 FAQ
        if (toolTask && StringUtils.hasText(lastResponse) && toolAnswerGrounding.looksLikeToolAnswer(lastResponse)) {
            log.info("思考模式回退工具执行结果");
            persistMemory(conversationId, plan, workingMemory, lastReflection, lastResponse);
            agentTraceService.endRun("fallback-tool", lastResponse);
            return lastResponse;
        }

        // 通用兜底回复
        String fallback = StringUtils.hasText(lastResponse)
                ? lastResponse
                : "抱歉，暂时无法完成您的请求，请稍后重试或联系人工客服。";
        if (lastReflection != null) {
            persistMemory(conversationId, plan, workingMemory, lastReflection, fallback);
        }
        agentTraceService.endRun("fallback", fallback);
        return fallback;
    }

    /**
     * 预检索知识库：默认 hybrid（关键词 ∪ 向量）。
     *
     * @param userMessage 用户问题
     * @return 命中的知识条目列表
     */
    private List<KnowledgeHit> prefetchKnowledge(String userMessage) {
        return RagMetricsContext.callWith(RagRetrievalSource.AGENT_PREFETCH,
                () -> ragService.searchHits(userMessage));
    }

    /**
     * 将知识库命中列表格式化为工作记忆可用的文本块。
     *
     * @param hits 知识库命中列表
     * @return 格式化后的知识块文本
     */
    private static String formatKnowledgeBlock(List<KnowledgeHit> hits) {
        if (hits == null || hits.isEmpty()) {
            return "（未命中知识库，执行阶段必须调用 searchKnowledge）";
        }
        return hits.stream()
                .map(h -> "- " + h.getContent())
                .collect(Collectors.joining("\n"));
    }

    /**
     * 规划阶段：根据用户问题、历史记忆与预检索知识生成执行计划。
     *
     * @param userMessage    用户问题
     * @param priorMemory    历史工作记忆
     * @param knowledgeBlock 预检索知识块
     * @param conversationId 会话标识
     * @return 解析后的 Agent 计划
     */
    private AgentPlan plan(String userMessage, String priorMemory, String knowledgeBlock, boolean toolTask, String conversationId) {
        String userPrompt = toolTask ? """
                【用户问题】
                %s

                【历史工作记忆】
                %s

                【任务类型】查单/工单/工具类（必须调用 queryOrder 或 createWorkOrder，不要用 searchKnowledge FAQ 代替）
                """.formatted(userMessage, blankToNone(priorMemory))
                : """
                【用户问题】
                %s

                【历史工作记忆】
                %s

                【预检索知识库（供规划参考）】
                %s
                """.formatted(userMessage, blankToNone(priorMemory), knowledgeBlock);

        String raw = chatClient.prompt()
                .system(AgentPrompts.PLANNER_SYSTEM)
                .user(userPrompt)
                .options(llmChatOptionsFactory.planOptions())
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                .call()
                .content();
        return AgentJsonParser.parsePlan(raw);
    }

    /**
     * 执行阶段：按当前计划调用工具并生成回复草稿。
     *
     * @param userMessage    用户问题
     * @param workingMemory  当前工作记忆
     * @param plan           执行计划
     * @param knowledgeBlock 知识库原文块
     * @param policyQuestion 是否为政策类问题
     * @param conversationId 会话标识
     * @param iteration      当前迭代轮次
     * @return 本轮执行生成的回复
     */
    private String execute(String userMessage,
                           String workingMemory,
                           AgentPlan plan,
                           String knowledgeBlock,
                           boolean policyQuestion,
                           boolean toolTask,
                           String conversationId,
                           int iteration) {
        String policyExtra = policyQuestion ? """

                【政策类问题 · 必须遵守】
                已预检索知识库原文如下，你的回复只能基于此（可先调用 searchKnowledge 核对）：
                %s
                禁止添加原文没有的「联系客服」「支付成功后」等表述。
                """.formatted(knowledgeBlock) : "";

        String toolExtra = toolTask ? """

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
                blankToNone(workingMemory));

        String userPrompt = iteration == 1
                ? userMessage
                : toolTask
                ? "反思认为上一轮不准确。请重新调用 queryOrder/createWorkOrder 并仅依据工具返回作答：\n" + userMessage
                : "反思认为上一轮不准确。请仅依据知识库原文重新回答：\n" + userMessage;

        return chatClient.prompt()
                .system(system)
                .user(userPrompt)
                .options(llmChatOptionsFactory.executeOptions())
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                .tools(agentTools)
                .call()
                .content();
    }

    /**
     * 反思阶段：评估本轮回复是否满足计划成功标准。
     *
     * @param userMessage    用户问题
     * @param plan           当前计划
     * @param workingMemory  工作记忆
     * @param knowledgeBlock 知识库原文
     * @param lastResponse   本轮回复草稿
     * @param conversationId 会话标识
     * @return 反思结果
     */
    private AgentReflection reflect(String userMessage,
                                    AgentPlan plan,
                                    String workingMemory,
                                    String knowledgeBlock,
                                    String lastResponse,
                                    boolean toolTask,
                                    String conversationId) {
        String reflectSystem = toolTask ? AgentPrompts.REFLECTOR_TOOL_SYSTEM : AgentPrompts.REFLECTOR_POLICY_SYSTEM;
        String userPrompt = toolTask ? """
                【用户问题】
                %s

                【计划目标】%s
                【成功标准】%s

                【工具执行结果（评估依据，以 queryOrder/createWorkOrder 返回为准）】
                %s

                【本轮回复草稿】
                %s
                """.formatted(
                userMessage,
                plan.goal(),
                plan.successCriteria(),
                blankToNone(workingMemory),
                blankToNone(lastResponse))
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
                userMessage,
                plan.goal(),
                plan.successCriteria(),
                knowledgeBlock,
                blankToNone(workingMemory),
                blankToNone(lastResponse));

        String raw = chatClient.prompt()
                .system(reflectSystem)
                .user(userPrompt)
                .options(llmChatOptionsFactory.reflectOptions())
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                .call()
                .content();
        return AgentJsonParser.parseReflection(raw);
    }

    /**
     * 选取候选最终答复：优先使用反思器给出的 finalAnswer。
     *
     * @param reflection   反思结果
     * @param lastResponse 执行阶段回复
     * @param hits         知识库命中（当前未直接使用，保留供扩展）
     * @return 候选答复文本
     */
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

    private static String buildInitialMemory(String priorMemory, AgentPlan plan, String knowledgeBlock, boolean toolTask) {
        StringBuilder sb = new StringBuilder();
        if (StringUtils.hasText(priorMemory)) {
            sb.append("【会话工作记忆】\n").append(priorMemory).append("\n");
        }
        if (!toolTask) {
            sb.append("【预检索知识库原文】\n").append(knowledgeBlock).append("\n");
        } else {
            sb.append("【任务类型】查单/工单（以工具返回为准，勿用 FAQ 替代）\n");
        }
        sb.append("【本轮计划】\n目标：").append(plan.goal())
                .append("\n步骤：").append(String.join("；", plan.steps()))
                .append("\n成功标准：").append(plan.successCriteria());
        return sb.toString();
    }

    /**
     * 持久化本轮工作记忆摘要，供后续对话轮次复用。
     *
     * @param conversationId 会话标识
     * @param plan           当前计划
     * @param workingMemory  完整工作记忆
     * @param reflection     最近反思结果
     * @param finalAnswer    最终答复
     */
    private void persistMemory(String conversationId,
                               AgentPlan plan,
                               String workingMemory,
                               AgentReflection reflection,
                               String finalAnswer) {
        String summary = """
                最近目标：%s
                最近结论：%s（satisfied=%s）
                最终答复摘要：%s
                """.formatted(
                plan.goal(),
                reflection != null ? reflection.reason() : "",
                reflection != null && reflection.satisfied(),
                truncate(finalAnswer, 500));
        workingMemoryStore.save(conversationId, summary + "\n" + truncate(workingMemory, 1500));
    }

    /**
     * 构建本轮初始工作记忆，合并历史记忆、知识块与计划。
     */
    private static String buildInitialMemory(String priorMemory, AgentPlan plan, String knowledgeBlock) {
        return buildInitialMemory(priorMemory, plan, knowledgeBlock, false);
    }

    /**
     * 向工作记忆追加一个带标题的段落。
     *
     * @param memory  原工作记忆
     * @param title   段落标题
     * @param content 段落内容
     * @return 追加后的工作记忆
     */
    private static String appendSection(String memory, String title, String content) {
        return memory + "\n\n【" + title + "】\n" + content;
    }

    /**
     * 空白字符串转为占位符「（无）」。
     *
     * @param s 输入字符串
     * @return 非空原值或占位符
     */
    private static String blankToNone(String s) {
        return StringUtils.hasText(s) ? s : "（无）";
    }

    /**
     * 截断过长文本并追加省略号。
     *
     * @param s   输入文本
     * @param max 最大长度
     * @return 截断后的文本
     */
    private static String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max) + "..." ;
    }
}
