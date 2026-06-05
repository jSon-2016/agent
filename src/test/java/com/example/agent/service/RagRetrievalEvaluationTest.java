package com.example.agent.service;

import com.example.agent.dto.RagEvalReport;
import com.example.agent.support.RagTestConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * RAG 检索评测：打印 keyword / vector / hybrid 命中率对比（不依赖外部中间件）。
 * <p>
 * 向量库未 mock 时为不可用，vector 模式命中率为 0，hybrid 与 keyword 一致。
 * </p>
 */
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = {RagTestConfiguration.class, RagRetrievalEvaluationTest.EvalConfig.class})
class RagRetrievalEvaluationTest {

    @Autowired
    private RagEvaluationService ragEvaluationService;

    @Test
    void printEvaluationReport() {
        RagEvalReport report = ragEvaluationService.evaluate();
        System.out.println("=== RAG 检索评测（10 条 QA）===");
        System.out.println("向量库可用: " + report.isVectorAvailable());
        for (RagEvalReport.RagEvalModeSummary m : report.getModes()) {
            System.out.printf("%n【%s】命中 %d/%d = %.0f%%%n",
                    m.getMode(), m.getHits(), m.getTotal(), m.getHitRate());
            m.getCases().forEach(c ->
                    System.out.printf("  %s %s -> %s%n",
                            c.isHit() ? "✓" : "✗", c.getId(), c.getQuestion()));
        }
        assertEquals(3, report.getModes().size());
        var keyword = report.getModes().stream()
                .filter(m -> "keyword".equals(m.getMode()))
                .findFirst().orElseThrow();
        var hybrid = report.getModes().stream()
                .filter(m -> "hybrid".equals(m.getMode()))
                .findFirst().orElseThrow();
        assertTrue(hybrid.getHits() >= keyword.getHits(),
                "hybrid 命中数应不少于 keyword");
    }

    @org.springframework.context.annotation.Configuration
    static class EvalConfig {
        @org.springframework.context.annotation.Bean
        RagEvaluationService ragEvaluationService(RAGService ragService,
                                                  com.example.agent.vector.DashVectorKnowledgeService dashVector) {
            return new RagEvaluationService(ragService, dashVector);
        }
    }
}
