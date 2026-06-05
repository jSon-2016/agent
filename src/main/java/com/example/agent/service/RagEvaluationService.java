package com.example.agent.service;

import com.example.agent.dto.RagEvalCaseResult;
import com.example.agent.dto.RagEvalReport;
import com.example.agent.vector.DashVectorKnowledgeService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.agent.dto.KnowledgeHit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * RAG 检索方案评测：对固定 10 条 QA 统计 keyword / vector / hybrid 命中率。
 */
@Service
public class RagEvaluationService {

    private static final Logger log = LoggerFactory.getLogger(RagEvaluationService.class);

    private final RAGService ragService;
    private final DashVectorKnowledgeService dashVectorKnowledgeService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public RagEvaluationService(RAGService ragService,
                              DashVectorKnowledgeService dashVectorKnowledgeService) {
        this.ragService = ragService;
        this.dashVectorKnowledgeService = dashVectorKnowledgeService;
    }

    public RagEvalReport evaluate() {
        List<Map<String, Object>> cases = loadCases();
        RagEvalReport report = new RagEvalReport();
        report.setVectorAvailable(dashVectorKnowledgeService.isAvailable());
        if (!report.isVectorAvailable()) {
            report.setVectorUnavailableReason(dashVectorKnowledgeService.getUnavailableReason());
        }

        for (RagRetrievalMode mode : List.of(
                RagRetrievalMode.KEYWORD,
                RagRetrievalMode.VECTOR,
                RagRetrievalMode.HYBRID)) {
            report.getModes().add(evaluateMode(mode, cases, report.isVectorAvailable()));
        }
        return report;
    }

    private RagEvalReport.RagEvalModeSummary evaluateMode(RagRetrievalMode mode,
                                                          List<Map<String, Object>> cases,
                                                          boolean vectorAvailable) {
        RagEvalReport.RagEvalModeSummary summary = new RagEvalReport.RagEvalModeSummary();
        summary.setMode(mode.name().toLowerCase());
        summary.setTotal(cases.size());

        int hitCount = 0;
        for (Map<String, Object> c : cases) {
            String id = String.valueOf(c.get("id"));
            String question = String.valueOf(c.get("question"));
            @SuppressWarnings("unchecked")
            List<String> mustContain = (List<String>) c.get("mustContain");

            List<KnowledgeHit> hits = ragService.searchHitsByMode(question, mode);
            boolean hit = isHit(hits, mustContain);
            String top = hits.isEmpty() ? "" : hits.get(0).getContent();
            if (hit) {
                hitCount++;
            }
            summary.getCases().add(new RagEvalCaseResult(id, question, hit, top));
        }

        summary.setHits(hitCount);
        summary.setHitRate(cases.isEmpty() ? 0 : (hitCount * 100.0 / cases.size()));
        if (mode == RagRetrievalMode.VECTOR && !vectorAvailable) {
            log.warn("VECTOR 模式未配置 DashVector，命中率可能为 0");
        }
        return summary;
    }

    private boolean isHit(List<KnowledgeHit> hits, List<String> mustContain) {
        if (hits == null || hits.isEmpty() || mustContain == null || mustContain.isEmpty()) {
            return false;
        }
        String merged = hits.stream()
                .map(KnowledgeHit::getContent)
                .filter(StringUtils::hasText)
                .reduce("", (a, b) -> a + b);
        for (String token : mustContain) {
            if (!merged.contains(token)) {
                return false;
            }
        }
        return true;
    }

    private List<Map<String, Object>> loadCases() {
        try (InputStream in = new ClassPathResource("eval/rag-qa-cases.json").getInputStream()) {
            return objectMapper.readValue(in, new TypeReference<>() {});
        } catch (Exception e) {
            throw new IllegalStateException("加载评测用例失败: eval/rag-qa-cases.json", e);
        }
    }
}
