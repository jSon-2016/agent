package com.example.agent.vector;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DashVectorScoringTest {

    @Test
    void meetsThreshold_usesDistanceNotSimilarity() {
        // 距离 0.2 → 相似度 0.8，旧逻辑 score>=0.5 会误杀
        assertTrue(DashVectorScoring.meetsThreshold(0.2f, 0.5));
        assertTrue(DashVectorScoring.meetsThreshold(0.55f, 0.4));
        assertFalse(DashVectorScoring.meetsThreshold(0.7f, 0.4));
    }
}
