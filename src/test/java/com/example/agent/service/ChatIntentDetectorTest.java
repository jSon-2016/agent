package com.example.agent.service;

import com.example.agent.config.AgentIntentProperties;
import com.example.agent.intent.ChatIntentType;
import com.example.agent.intent.IntentClassificationSource;
import com.example.agent.intent.LlmChatIntentClassifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatIntentDetectorTest {

    @Mock
    private LlmChatIntentClassifier llmClassifier;
    @Mock
    private RepeatedQuestionCacheService questionCacheService;

    private AgentIntentProperties properties;
    private ChatIntentDetector detector;

    @BeforeEach
    void setUp() {
        properties = new AgentIntentProperties();
        properties.setLlmEnabled(true);
        properties.setFallbackRegexEnabled(true);
        properties.setCacheEnabled(true);
        detector = new ChatIntentDetector(properties, llmClassifier, questionCacheService);
    }

    @Test
    void orderQueryRegexOverridesLlm() {
        when(questionCacheService.getIntent(anyString())).thenReturn(Optional.empty());

        var result = detector.classifyDetailed("帮我查订单 ORD-2024-001");

        assertTrue(result.needsTools());
        assertEquals(ChatIntentType.TOOL, result.intent());
        assertEquals(IntentClassificationSource.REGEX, result.source());
        verify(llmClassifier, never()).classify(anyString());
    }

    @Test
    void llmClassifiesFaq() {
        when(questionCacheService.getIntent("退货政策")).thenReturn(Optional.empty());
        when(llmClassifier.classify("退货政策")).thenReturn(Optional.of(ChatIntentType.FAQ));

        var result = detector.classifyDetailed("退货政策");

        assertFalse(result.needsTools());
        assertEquals(ChatIntentType.FAQ, result.intent());
        assertEquals(IntentClassificationSource.LLM, result.source());
        verify(questionCacheService).putIntent("退货政策", ChatIntentType.FAQ);
    }

    @Test
    void regexClassifiesTool_byLogisticsPhrase() {
        when(questionCacheService.getIntent(anyString())).thenReturn(Optional.empty());

        var result = detector.classifyDetailed("我的包裹到哪了");

        assertTrue(result.needsTools());
        assertEquals(IntentClassificationSource.REGEX, result.source());
        verify(llmClassifier, never()).classify(anyString());
    }

    @Test
    void llmFails_fallbackRegexFaq() {
        when(questionCacheService.getIntent(anyString())).thenReturn(Optional.empty());
        when(llmClassifier.classify("价保怎么申请")).thenReturn(Optional.empty());

        var result = detector.classifyDetailed("价保怎么申请");

        assertFalse(result.needsTools());
        assertEquals(IntentClassificationSource.REGEX, result.source());
    }

    @Test
    void cacheHit_skipsLlm() {
        when(questionCacheService.getIntent("退款多久到账")).thenReturn(Optional.of(ChatIntentType.FAQ));

        var result = detector.classifyDetailed("退款多久到账");

        assertFalse(result.needsTools());
        assertEquals(IntentClassificationSource.CACHE, result.source());
        verify(llmClassifier, never()).classify(anyString());
    }

    @Test
    void llmDisabled_usesRegexOnly() {
        properties.setLlmEnabled(false);
        when(questionCacheService.getIntent(anyString())).thenReturn(Optional.empty());

        var result = detector.classifyDetailed("申请退款");

        assertTrue(result.needsTools());
        assertEquals(IntentClassificationSource.REGEX, result.source());
        verify(llmClassifier, never()).classify(anyString());
    }
}
