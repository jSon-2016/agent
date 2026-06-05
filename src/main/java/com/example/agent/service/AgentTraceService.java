package com.example.agent.service;

import com.example.agent.intent.IntentClassificationResult;
import com.example.agent.agent.AgentPlan;
import com.example.agent.agent.AgentReflection;
import com.example.agent.config.AgentTraceProperties;
import com.example.agent.security.SecurityUtils;
import com.example.agent.trace.AgentTraceContext;
import com.example.agent.trace.AgentTracePhase;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Agent 链路追踪：结构化日志 + 可选 MySQL / Langfuse。
 */
@Service
public class AgentTraceService {

    private static final Logger log = LoggerFactory.getLogger(AgentTraceService.class);
    private static final Logger traceLog = LoggerFactory.getLogger("AGENT_TRACE");

    private final AgentTraceProperties properties;
    private final AgentTraceDbWriter dbWriter;
    private final LangfuseTraceReporter langfuseReporter;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AgentTraceService(AgentTraceProperties properties,
                             AgentTraceDbWriter dbWriter,
                             LangfuseTraceReporter langfuseReporter) {
        this.properties = properties;
        this.dbWriter = dbWriter;
        this.langfuseReporter = langfuseReporter;
    }

    public void beginRun(String conversationId, String userMessage, boolean thinkMode) {
        if (!properties.isEnabled()) {
            return;
        }
        if (AgentTraceContext.current() != null) {
            return;
        }
        String userId = SecurityUtils.getCurrentUserId();
        AgentTraceContext.begin(conversationId, userId, thinkMode, userMessage);
        record(AgentTracePhase.RUN_START, null, 0, mapOf(
                "thinkMode", thinkMode,
                "userMessage", userMessage
        ));
    }

    /**
     * 记录小模型/正则意图分类结果（phase=INTENT）。
     */
    public void recordIntent(IntentClassificationResult result) {
        if (!properties.isEnabled() || result == null) {
            return;
        }
        if (AgentTraceContext.current() == null) {
            return;
        }
        record(AgentTracePhase.INTENT, null, result.durationMs(), mapOf(
                "intent", result.intent().name(),
                "source", result.source().name(),
                "needsTools", result.needsTools(),
                "messagePreview", truncate(result.messagePreview())
        ));
        langfuseReporter.appendSpan("intent:" + result.intent().name(),
                result.messagePreview(), result.source().name(), result.durationMs());
    }

    public void setIteration(int iteration) {
        if (!properties.isEnabled()) {
            return;
        }
        AgentTraceContext.setIteration(iteration);
    }

    public void recordPlan(AgentPlan plan, long durationMs) {
        record(AgentTracePhase.PLAN, null, durationMs, mapOf(
                "goal", plan.goal(),
                "steps", plan.steps(),
                "successCriteria", plan.successCriteria()
        ));
        langfuseReporter.appendSpan("plan", toJson(plan), null, durationMs);
    }

    public void recordExecute(int iteration, String response, long durationMs) {
        record(AgentTracePhase.EXECUTE, null, durationMs, mapOf(
                "iteration", iteration,
                "responsePreview", truncate(response)
        ));
        langfuseReporter.appendSpan("execute-" + iteration, null, truncate(response), durationMs);
    }

    public void recordReflect(int iteration, AgentReflection reflection, long durationMs) {
        record(AgentTracePhase.REFLECT, null, durationMs, mapOf(
                "iteration", iteration,
                "satisfied", reflection.satisfied(),
                "reason", reflection.reason(),
                "revisedPlan", reflection.revisedPlan(),
                "finalAnswerPreview", truncate(reflection.finalAnswer())
        ));
        langfuseReporter.appendSpan("reflect-" + iteration, null, toJson(reflection), durationMs);
    }

    public void recordTool(String toolName, Object[] args, Object result, long durationMs, Throwable error) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("args", args);
        if (error != null) {
            payload.put("error", error.getMessage());
        } else {
            payload.put("resultPreview", truncate(String.valueOf(result)));
        }
        record(AgentTracePhase.TOOL, toolName, durationMs, payload);
        langfuseReporter.appendSpan("tool:" + toolName, toJson(args), truncate(String.valueOf(result)), durationMs);
    }

    public void endRun(String status, String finalAnswer) {
        if (!properties.isEnabled()) {
            return;
        }
        try {
            record(AgentTracePhase.RUN_END, null, 0, mapOf(
                    "status", status,
                    "finalAnswerPreview", truncate(finalAnswer)
            ));
            langfuseReporter.flushRun(status, finalAnswer);
        } finally {
            AgentTraceContext.clear();
        }
    }

    private void record(AgentTracePhase phase, String toolName, long durationMs, Map<String, Object> payload) {
        AgentTraceContext.Run run = AgentTraceContext.current();
        if (run == null) {
            return;
        }
        String payloadJson = toJson(payload);
        if (properties.isLogEnabled()) {
            traceLog.info("traceId={} conversationId={} userId={} thinkMode={} iteration={} phase={} tool={} durationMs={} payload={}",
                    run.traceId,
                    run.conversationId,
                    run.userId,
                    run.thinkMode,
                    run.iteration,
                    phase.name(),
                    toolName != null ? toolName : "-",
                    durationMs,
                    payloadJson);
        }
        if (properties.isDbEnabled()) {
            dbWriter.save(run, phase, toolName, durationMs, payloadJson);
        }
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return String.valueOf(obj);
        }
    }

    private String truncate(String s) {
        if (!StringUtils.hasText(s)) {
            return s;
        }
        int max = properties.getMaxPayloadLength();
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }

    @SafeVarargs
    private static Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            m.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return m;
    }
}
