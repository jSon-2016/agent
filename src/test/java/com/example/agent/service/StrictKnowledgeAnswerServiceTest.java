package com.example.agent.service;

import com.example.agent.config.AgentChatProperties;
import com.example.agent.config.AgentRagProperties;
import com.example.agent.dto.KnowledgeHit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.memory.ChatMemory;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StrictKnowledgeAnswerServiceTest {

    @Mock
    private RAGService ragService;
    @Mock
    private KnowledgeReplyFormatter formatter;
    @Mock
    private ChatIntentDetector chatIntentDetector;
    @Mock
    private ChatMemory chatMemory;

    private AgentChatProperties chatProperties;
    private AgentRagProperties ragProperties;
    private StrictKnowledgeAnswerService service;

    @BeforeEach
    void setUp() {
        chatProperties = new AgentChatProperties();
        chatProperties.setStrictKnowledgeAccuracy(true);
        ragProperties = new AgentRagProperties();
        ragProperties.setStrictKeywordOnly(true);
        service = new StrictKnowledgeAnswerService(
                ragService, formatter, chatProperties, ragProperties, chatIntentDetector, chatMemory);
    }

    @Test
    void tryAnswerStrict_hit_returnsFormattedKnowledgeOnly() {
        when(chatIntentDetector.needsTools("退货政策")).thenReturn(false);
        when(ragService.searchHitsByKeyword("退货政策"))
                .thenReturn(List.of(new KnowledgeHit("退货", "支持7天无理由退货")));
        when(formatter.format(any())).thenReturn("您好！支持7天无理由退货");

        Optional<String> reply = service.tryAnswerStrict("退货政策", "u1:default");

        assertTrue(reply.isPresent());
        assertEquals("您好！支持7天无理由退货", reply.get());
        verify(chatMemory).add(eq("u1:default"), anyList());
    }

    @Test
    void tryAnswerStrict_noHit_returnsFixedMessageWithoutLlm() {
        when(chatIntentDetector.needsTools("火星运费")).thenReturn(false);
        when(ragService.searchHitsByKeyword("火星运费")).thenReturn(List.of());

        Optional<String> reply = service.tryAnswerStrict("火星运费", "u1:default");

        assertEquals(StrictKnowledgeAnswerService.NO_KNOWLEDGE_REPLY, reply.orElseThrow());
        verify(formatter, never()).format(any());
    }

    @Test
    void tryAnswerStrict_toolIntent_notHandled() {
        when(chatIntentDetector.needsTools("查订单 ORD-001")).thenReturn(true);

        assertTrue(service.tryAnswerStrict("查订单 ORD-001", "u1:default").isEmpty());
        verify(ragService, never()).searchHitsByKeyword(any());
    }
}
