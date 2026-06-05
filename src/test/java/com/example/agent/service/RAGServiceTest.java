package com.example.agent.service;

import com.example.agent.config.AgentRagProperties;
import com.example.agent.dto.KnowledgeHit;
import com.example.agent.support.RagTestConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = RagTestConfiguration.class)
class RAGServiceTest {

    @Autowired
    private RAGService ragService;

    @Autowired
    private AgentRagProperties ragProperties;

    @Test
    void searchHitsByKeyword_matchesAliasInQuestion() {
        List<KnowledgeHit> hits = ragService.searchHitsByKeyword("我想了解退货政策");
        assertFalse(hits.isEmpty());
        assertTrue(hits.get(0).getContent().contains("7天无理由"));
    }

    @Test
    void searchHitsByKeyword_emptyQuestionReturnsEmpty() {
        assertTrue(ragService.searchHitsByKeyword("").isEmpty());
        assertTrue(ragService.searchHitsByKeyword(null).isEmpty());
    }

    @Test
    void searchHits_hybridWithoutVectorEqualsKeyword() {
        ragProperties.setHybridEnabled(true);
        List<KnowledgeHit> hybrid = ragService.searchHitsHybrid("退款多久能到账");
        List<KnowledgeHit> keyword = ragService.searchHitsByKeyword("退款多久能到账");
        assertFalse(keyword.isEmpty());
        assertEquals(keyword.size(), hybrid.size());
    }

    @Test
    void search_usesCacheAndReturnsJoinedContent() {
        String first = ragService.search("保修多久");
        String second = ragService.search("保修多久");
        assertFalse(first.contains("暂无相关知识"));
        assertEquals(first, second);
        assertTrue(first.contains("保修"));
    }

    @Test
    void searchHits_keywordOnlyWhenHybridDisabled() {
        ragProperties.setHybridEnabled(false);
        List<KnowledgeHit> hits = ragService.searchHits("发快递用什么");
        assertFalse(hits.isEmpty());
        assertTrue(hits.stream().anyMatch(h -> h.getContent().contains("顺丰")));
    }
}
