package com.example.agent.repository;

import com.example.agent.entity.AgentTraceRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AgentTraceRecordRepository extends JpaRepository<AgentTraceRecord, Long> {

    List<AgentTraceRecord> findByConversationIdOrderByCreatedAtAscIdAsc(String conversationId);

    List<AgentTraceRecord> findByTraceIdOrderByCreatedAtAscIdAsc(String traceId);
}
