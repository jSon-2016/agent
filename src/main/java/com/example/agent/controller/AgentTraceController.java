package com.example.agent.controller;

import com.example.agent.entity.AgentTraceRecord;
import com.example.agent.repository.AgentTraceRecordRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Agent 链路追踪查询（需 ADMIN，且 agent.trace.db-enabled=true）。
 */
@RestController
@RequestMapping("/api/agent/trace")
public class AgentTraceController {

    @Autowired
    private AgentTraceRecordRepository traceRepository;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<AgentTraceRecord> list(
            @RequestParam(value = "conversationId", required = false) String conversationId,
            @RequestParam(value = "traceId", required = false) String traceId) {
        if (StringUtils.hasText(traceId)) {
            return traceRepository.findByTraceIdOrderByCreatedAtAscIdAsc(traceId);
        }
        if (StringUtils.hasText(conversationId)) {
            return traceRepository.findByConversationIdOrderByCreatedAtAscIdAsc(conversationId);
        }
        throw new IllegalArgumentException("请提供 conversationId 或 traceId");
    }
}
