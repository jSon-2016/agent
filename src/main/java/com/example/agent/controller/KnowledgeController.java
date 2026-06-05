package com.example.agent.controller;

import com.example.agent.dto.KnowledgeHit;
import com.example.agent.dto.KnowledgeSearchResponse;
import com.example.agent.dto.RagEvalReport;
import com.example.agent.dto.RagSlaReport;
import com.example.agent.rag.RagMetricsContext;
import com.example.agent.rag.RagRetrievalSource;
import com.example.agent.service.KnowledgeBaseLoader;
import com.example.agent.service.RAGService;
import com.example.agent.service.RagEvaluationService;
import com.example.agent.service.RagRetrievalMetricsService;
import com.example.agent.service.RagRetrievalMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.time.LocalDate;
import java.util.stream.Collectors;

/**
 * 知识库直连检索控制器（不经过大模型）。
 */
@RestController
@RequestMapping("/api/agent/knowledge")
public class KnowledgeController {

    @Autowired
    private RAGService ragService;
    @Autowired
    private KnowledgeBaseLoader knowledgeBaseLoader;
    @Autowired
    private RagEvaluationService ragEvaluationService;
    @Autowired
    private RagRetrievalMetricsService ragRetrievalMetricsService;

    /**
     * 检索知识库。
     *
     * @param q    用户问题
     * @param mode 检索模式：hybrid（默认）、keyword、vector
     */
    @GetMapping("/search")
    public KnowledgeSearchResponse search(
            @RequestParam("q") String q,
            @RequestParam(value = "mode", defaultValue = "hybrid") String mode) {
        RagRetrievalMode retrievalMode = RagRetrievalMode.from(mode);
        List<KnowledgeHit> hits = RagMetricsContext.callWith(RagRetrievalSource.MANUAL,
                () -> ragService.searchHitsByMode(q, retrievalMode));
        String content = hits.stream()
                .map(KnowledgeHit::getContent)
                .collect(Collectors.joining("\n"));
        return KnowledgeSearchResponse.of(q, hits, content);
    }

    /**
     * 对 10 条固定 QA 评测 keyword / vector / hybrid 命中率（需 ADMIN）。
     */
    @GetMapping("/eval")
    @PreAuthorize("hasRole('ADMIN')")
    public RagEvalReport evaluate() {
        RagMetricsContext.skip();
        try {
            return ragEvaluationService.evaluate();
        } finally {
            RagMetricsContext.clear();
        }
    }

    /**
     * 线上 RAG 命中/未命中与 SLA 汇总（需 ADMIN）。
     *
     * @param date 单日，默认今天
     * @param from 起始日期（含），与 to 联用
     * @param to   结束日期（含），默认今天
     */
    @GetMapping("/sla")
    @PreAuthorize("hasRole('ADMIN')")
    public RagSlaReport sla(
            @RequestParam(value = "date", required = false) String date,
            @RequestParam(value = "from", required = false) String from,
            @RequestParam(value = "to", required = false) String to) {
        LocalDate end = parseDate(to, LocalDate.now());
        LocalDate start;
        if (date != null && !date.isBlank()) {
            start = end = parseDate(date, end);
        } else if (from != null && !from.isBlank()) {
            start = parseDate(from, end);
        } else {
            start = end;
        }
        return ragRetrievalMetricsService.querySla(start, end);
    }

    private static LocalDate parseDate(String raw, LocalDate fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        return LocalDate.parse(raw.trim());
    }

    @PostMapping("/reload")
    @PreAuthorize("hasRole('ADMIN')")
    public KnowledgeSearchResponse reload() {
        knowledgeBaseLoader.reload();
        return KnowledgeSearchResponse.of("reload", List.of(), "知识库已重新加载");
    }
}
