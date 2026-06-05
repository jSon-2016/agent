package com.example.agent.service;

import com.example.agent.config.AgentTraceProperties;
import com.example.agent.trace.AgentTraceContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 可选 Langfuse Public Ingestion API 上报（异步、失败仅 warn）。
 */
@Component
public class LangfuseTraceReporter {

    private static final Logger log = LoggerFactory.getLogger(LangfuseTraceReporter.class);

    private final AgentTraceProperties properties;
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public LangfuseTraceReporter(AgentTraceProperties properties) {
        this.properties = properties;
    }

    public boolean isReady() {
        return properties.isLangfuseEnabled()
                && StringUtils.hasText(properties.getLangfusePublicKey())
                && StringUtils.hasText(properties.getLangfuseSecretKey());
    }

    public void appendSpan(String name, String input, String output, long durationMs) {
        if (!isReady()) {
            return;
        }
        AgentTraceContext.Run run = AgentTraceContext.current();
        if (run == null) {
            return;
        }
        String spanId = UUID.randomUUID().toString();
        Instant end = Instant.now();
        Instant start = end.minusMillis(Math.max(0, durationMs));

        Map<String, Object> span = new HashMap<>();
        span.put("id", UUID.randomUUID().toString());
        span.put("type", "span-create");
        span.put("timestamp", end.toString());
        Map<String, Object> body = new HashMap<>();
        body.put("id", spanId);
        body.put("traceId", run.traceId);
        body.put("name", name);
        body.put("startTime", start.toString());
        body.put("endTime", end.toString());
        if (StringUtils.hasText(input)) {
            body.put("input", truncate(input, properties.getMaxPayloadLength()));
        }
        if (StringUtils.hasText(output)) {
            body.put("output", truncate(output, properties.getMaxPayloadLength()));
        }
        span.put("body", body);
        run.langfuseBatch.add(span);
    }

    public void flushRun(String status, String finalAnswer) {
        if (!isReady()) {
            return;
        }
        AgentTraceContext.Run run = AgentTraceContext.current();
        if (run == null) {
            return;
        }
        try {
            Map<String, Object> traceEvent = new HashMap<>();
            traceEvent.put("id", UUID.randomUUID().toString());
            traceEvent.put("type", "trace-create");
            traceEvent.put("timestamp", run.startedAt.toString());
            Map<String, Object> traceBody = new HashMap<>();
            traceBody.put("id", run.traceId);
            traceBody.put("name", run.thinkMode ? "reflective-agent" : "direct-chat");
            traceBody.put("sessionId", run.conversationId);
            if (StringUtils.hasText(run.userId)) {
                traceBody.put("userId", run.userId);
            }
            traceBody.put("input", truncate(run.userMessage, properties.getMaxPayloadLength()));
            Map<String, Object> output = new HashMap<>();
            output.put("status", status);
            output.put("answer", truncate(finalAnswer, properties.getMaxPayloadLength()));
            traceBody.put("output", output);
            traceEvent.put("body", traceBody);

            run.langfuseBatch.add(0, traceEvent);
            postBatch(run.langfuseBatch);
        } catch (Exception e) {
            log.warn("Langfuse 上报失败 traceId={}: {}", run.traceId, e.getMessage());
        }
    }

    private void postBatch(List<Map<String, Object>> batch) {
        String host = properties.getLangfuseHost().replaceAll("/$", "");
        String url = host + "/api/public/ingestion";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String auth = properties.getLangfusePublicKey() + ":" + properties.getLangfuseSecretKey();
        headers.set("Authorization", "Basic " + Base64.getEncoder()
                .encodeToString(auth.getBytes(StandardCharsets.UTF_8)));

        Map<String, Object> body = Map.of("batch", batch);
        restTemplate.postForEntity(url, new HttpEntity<>(body, headers), String.class);
        log.debug("Langfuse ingestion ok trace batch size={}", batch.size());
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
