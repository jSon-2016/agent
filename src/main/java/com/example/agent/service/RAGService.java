package com.example.agent.service;

import com.example.agent.config.AgentRagProperties;
import com.example.agent.dto.KnowledgeHit;
import com.example.agent.vector.DashVectorKnowledgeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.concurrent.TimeUnit;

/**
 * RAG（检索增强生成）服务。
 * <p>
 * 默认 <b>hybrid</b>：关键词匹配 ∪ DashVector 向量检索，合并去重。
 * 支持按模式单独评测 keyword / vector / hybrid。
 * </p>
 */
@Service
public class RAGService {

    private final KnowledgeBaseLoader knowledgeBaseLoader;
    private final DashVectorKnowledgeService dashVectorKnowledgeService;
    private final RepeatedQuestionCacheService questionCacheService;
    private final AgentRagProperties ragProperties;
    private final RagRetrievalMetricsService metricsService;

    public RAGService(KnowledgeBaseLoader knowledgeBaseLoader,
                      DashVectorKnowledgeService dashVectorKnowledgeService,
                      RepeatedQuestionCacheService questionCacheService,
                      AgentRagProperties ragProperties,
                      @Autowired(required = false) RagRetrievalMetricsService metricsService) {
        this.knowledgeBaseLoader = knowledgeBaseLoader;
        this.dashVectorKnowledgeService = dashVectorKnowledgeService;
        this.questionCacheService = questionCacheService;
        this.ragProperties = ragProperties;
        this.metricsService = metricsService;
    }

    /**
     * 检索知识库并返回拼接文本（带 Redis 缓存）。
     */
    public String search(String question) {
        var cached = questionCacheService.getRagAnswer(question);
        if (cached.isPresent()) {
            return cached.get();
        }
        List<KnowledgeHit> hits = searchHits(question);
        String result = hits.isEmpty()
                ? "暂无相关知识。"
                : hits.stream().map(KnowledgeHit::getContent).collect(Collectors.joining("\n"));
        questionCacheService.putRagAnswer(question, result);
        return result;
    }

    /**
     * 默认检索：hybrid 开启时用合并策略，否则仅关键词。
     */
    public List<KnowledgeHit> searchHits(String question) {
        if (ragProperties.isHybridEnabled()) {
            return searchHitsHybrid(question);
        }
        return searchHitsByKeyword(question);
    }

    /**
     * Hybrid：关键词命中 + 向量语义检索，按内容去重（关键词结果优先保留）。
     */
    public List<KnowledgeHit> searchHitsHybrid(String question) {
        return timed(RagRetrievalMode.HYBRID, () -> searchHitsHybridInternal(question));
    }

    /**
     * 按指定模式检索（评测与 API mode 参数）。
     */
    public List<KnowledgeHit> searchHitsByMode(String question, RagRetrievalMode mode) {
        if (!StringUtils.hasText(question)) {
            return List.of();
        }
        return switch (mode) {
            case KEYWORD -> searchHitsByKeyword(question);
            case VECTOR -> searchHitsByVector(question);
            case HYBRID -> searchHitsHybrid(question);
        };
    }

    /**
     * 仅关键词匹配。
     */
    public List<KnowledgeHit> searchHitsByKeyword(String question) {
        return timed(RagRetrievalMode.KEYWORD, () -> {
            if (!StringUtils.hasText(question)) {
                return List.of();
            }
            return keywordSearch(question);
        });
    }

    /**
     * 仅向量检索；向量库未配置时返回空列表。
     */
    public List<KnowledgeHit> searchHitsByVector(String question) {
        return timed(RagRetrievalMode.VECTOR, () -> {
            if (!StringUtils.hasText(question) || !dashVectorKnowledgeService.isAvailable()) {
                return List.of();
            }
            return dashVectorKnowledgeService.similaritySearch(question);
        });
    }

    private List<KnowledgeHit> searchHitsHybridInternal(String question) {
        if (!StringUtils.hasText(question)) {
            return List.of();
        }
        List<KnowledgeHit> hits = new ArrayList<>();
        hits.addAll(keywordSearch(question));
        if (dashVectorKnowledgeService.isAvailable()) {
            hits.addAll(dashVectorKnowledgeService.similaritySearch(question));
        }
        return dedupeHits(hits);
    }

    private List<KnowledgeHit> timed(RagRetrievalMode mode, Supplier<List<KnowledgeHit>> action) {
        long start = System.nanoTime();
        List<KnowledgeHit> hits = action.get();
        recordMetrics(mode, hits, System.nanoTime() - start);
        return hits;
    }

    private void recordMetrics(RagRetrievalMode mode, List<KnowledgeHit> hits, long nanos) {
        if (metricsService == null) {
            return;
        }
        long ms = TimeUnit.NANOSECONDS.toMillis(nanos);
        metricsService.record(mode, hits != null && !hits.isEmpty(), ms);
    }

    private List<KnowledgeHit> keywordSearch(String question) {
        return knowledgeBaseLoader.getEntries().stream()
                .filter(e -> matchesQuestion(question, e.keyword()))
                .map(e -> new KnowledgeHit(e.keyword(), e.content()))
                .toList();
    }

    private List<KnowledgeHit> dedupeHits(List<KnowledgeHit> hits) {
        Map<String, KnowledgeHit> map = new LinkedHashMap<>();
        for (KnowledgeHit hit : hits) {
            String key = hit.getContent() != null ? hit.getContent() : "";
            map.putIfAbsent(key, hit);
        }
        return new ArrayList<>(map.values());
    }

    private boolean matchesQuestion(String question, String keywordField) {
        if (!StringUtils.hasText(keywordField)) {
            return false;
        }
        for (String alias : keywordField.split("[,，、]")) {
            String aliasTrim = alias.trim();
            if (StringUtils.hasText(aliasTrim) && question.contains(aliasTrim)) {
                return true;
            }
        }
        return false;
    }
}
