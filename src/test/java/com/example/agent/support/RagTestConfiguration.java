package com.example.agent.support;

import com.example.agent.config.AgentRagProperties;
import com.example.agent.config.KnowledgeBaseProperties;
import com.example.agent.config.SimilarQuestionCacheProperties;
import com.example.agent.service.KnowledgeBaseLoader;
import com.example.agent.service.RAGService;
import com.example.agent.service.RepeatedQuestionCacheService;
import com.example.agent.vector.DashVectorKnowledgeService;
import com.example.agent.service.RagRetrievalMetricsService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.ResourceLoader;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * RAGService 单元测试用最小 Spring 配置（无 Redis / DashVector）。
 */
@Configuration
public class RagTestConfiguration {

    @Bean
    KnowledgeBaseProperties knowledgeBaseProperties() {
        KnowledgeBaseProperties p = new KnowledgeBaseProperties();
        p.setPath("file:./knowledge/knowledge.txt");
        return p;
    }

    @Bean
    AgentRagProperties agentRagProperties() {
        return new AgentRagProperties();
    }

    @Bean
    SimilarQuestionCacheProperties similarQuestionCacheProperties() {
        SimilarQuestionCacheProperties p = new SimilarQuestionCacheProperties();
        p.setRagEnabled(false);
        p.setChatEnabled(false);
        return p;
    }

    @Bean
    ResourceLoader resourceLoader() {
        return new DefaultResourceLoader();
    }

    @Bean
    RepeatedQuestionCacheService repeatedQuestionCacheService(SimilarQuestionCacheProperties properties) {
        return new RepeatedQuestionCacheService(null, properties) {
            @Override
            public Optional<String> getRagAnswer(String question) {
                return Optional.empty();
            }

            @Override
            public void putRagAnswer(String question, String answer) {
            }

            @Override
            public void evictRag() {
            }
        };
    }

    @Bean
    DashVectorKnowledgeService dashVectorKnowledgeService() {
        DashVectorKnowledgeService svc = mock(DashVectorKnowledgeService.class);
        when(svc.isAvailable()).thenReturn(false);
        doNothing().when(svc).reindex(any(List.class));
        when(svc.similaritySearch(any())).thenReturn(List.of());
        return svc;
    }

    @Bean
    KnowledgeBaseLoader knowledgeBaseLoader(KnowledgeBaseProperties properties,
                                            ResourceLoader resourceLoader,
                                            DashVectorKnowledgeService dashVector,
                                            RepeatedQuestionCacheService cache) {
        return new KnowledgeBaseLoader(properties, resourceLoader, dashVector, cache);
    }

    @Bean
    RagRetrievalMetricsService ragRetrievalMetricsService(AgentRagProperties ragProperties) {
        return new RagRetrievalMetricsService(ragProperties, null);
    }

    @Bean
    RAGService ragService(KnowledgeBaseLoader loader,
                          DashVectorKnowledgeService dashVector,
                          RepeatedQuestionCacheService cache,
                          AgentRagProperties ragProperties,
                          RagRetrievalMetricsService metricsService) {
        return new RAGService(loader, dashVector, cache, ragProperties, metricsService);
    }
}
