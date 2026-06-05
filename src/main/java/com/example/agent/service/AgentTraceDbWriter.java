package com.example.agent.service;

import com.example.agent.entity.AgentTraceRecord;
import com.example.agent.repository.AgentTraceRecordRepository;
import com.example.agent.trace.AgentTraceContext;
import com.example.agent.trace.AgentTracePhase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 异步写入 t_agent_trace（避免 @Async 自调用失效）。
 */
@Component
public class AgentTraceDbWriter {

    private static final Logger log = LoggerFactory.getLogger(AgentTraceDbWriter.class);

    private final AgentTraceRecordRepository traceRepository;

    public AgentTraceDbWriter(AgentTraceRecordRepository traceRepository) {
        this.traceRepository = traceRepository;
    }

    @Async
    public void save(AgentTraceContext.Run run,
                     AgentTracePhase phase,
                     String toolName,
                     long durationMs,
                     String payloadJson) {
        try {
            AgentTraceRecord row = new AgentTraceRecord();
            row.setTraceId(run.traceId);
            row.setConversationId(run.conversationId);
            row.setUserId(run.userId);
            row.setIteration(run.iteration > 0 ? run.iteration : null);
            row.setPhase(phase.name());
            row.setToolName(toolName);
            row.setPayload(payloadJson);
            row.setDurationMs(durationMs > 0 ? durationMs : null);
            row.setCreatedAt(LocalDateTime.now());
            traceRepository.save(row);
        } catch (Exception e) {
            log.warn("写入 t_agent_trace 失败 traceId={}: {}", run.traceId, e.getMessage());
        }
    }
}
