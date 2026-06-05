package com.example.agent.service;

import com.example.agent.config.AgentRagProperties;
import com.example.agent.dto.RagSlaReport;
import com.example.agent.rag.RagMetricsContext;
import com.example.agent.rag.RagRetrievalSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RagRetrievalMetricsServiceTest {

    private AgentRagProperties properties;
    private RagRetrievalMetricsService service;

    @BeforeEach
    void setUp() {
        properties = new AgentRagProperties();
        properties.setSlaMinHitRatePercent(80.0);
        properties.setSlaMaxP95LatencyMs(500);
        service = new RagRetrievalMetricsService(properties, null);
    }

    @Test
    void recordHitAndMiss_bySource() {
        RagMetricsContext.runWith(RagRetrievalSource.STRICT, () -> service.record(RagRetrievalMode.KEYWORD, true, 50));
        RagMetricsContext.runWith(RagRetrievalSource.STRICT, () -> service.record(RagRetrievalMode.KEYWORD, false, 120));
        RagMetricsContext.runWith(RagRetrievalSource.TOOL, () -> service.record(RagRetrievalMode.HYBRID, true, 200));

        RagSlaReport report = service.querySla(LocalDate.now(), LocalDate.now());
        assertEquals(3, report.getTotalQueries());
        assertEquals(2, report.getHits());
        assertEquals(1, report.getMisses());
        assertEquals(66.67, report.getHitRatePercent(), 0.01);
        assertEquals(2, report.getBySource().size());
        assertFalse(report.getCompliance().isHitRateMet());
        assertTrue(report.getCompliance().isP95LatencyMet());
    }

    @Test
    void evalSourceIsSkipped() {
        RagMetricsContext.setSource(RagRetrievalSource.EVAL);
        service.record(RagRetrievalMode.HYBRID, true, 10);
        RagMetricsContext.clear();

        RagSlaReport report = service.querySla(LocalDate.now(), LocalDate.now());
        assertEquals(0, report.getTotalQueries());
    }

    @Test
    void skipFlagPreventsRecording() {
        RagMetricsContext.skip();
        RagMetricsContext.runWith(RagRetrievalSource.STRICT, () -> service.record(RagRetrievalMode.KEYWORD, true, 10));
        RagMetricsContext.clear();

        RagSlaReport report = service.querySla(LocalDate.now(), LocalDate.now());
        assertEquals(0, report.getTotalQueries());
    }

    @Test
    void p95LatencyTriggersSlaFailure() {
        for (int i = 0; i < 20; i++) {
            int latency = 100 + i * 50;
            RagMetricsContext.runWith(RagRetrievalSource.FAST_PATH,
                    () -> service.record(RagRetrievalMode.KEYWORD, true, latency));
        }
        RagSlaReport report = service.querySla(LocalDate.now(), LocalDate.now());
        assertTrue(report.getP95LatencyMs() > 500);
        assertFalse(report.getCompliance().isP95LatencyMet());
        assertFalse(report.getCompliance().isOverallMet());
    }
}
