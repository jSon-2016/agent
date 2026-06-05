package com.example.agent.service;

import com.example.agent.entity.Conversation;
import com.example.agent.repository.ConversationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConversationServiceTest {

    @Mock
    private ConversationRepository conversationRepository;

    private ConversationService conversationService;

    @BeforeEach
    void setUp() {
        conversationService = new ConversationService(conversationRepository);
    }

    @Test
    void requireOwned_returnsIdWhenMatch() {
        Conversation c = conversation("uuid-1", "vip01");
        when(conversationRepository.findByConversationIdAndUserId("uuid-1", "vip01"))
                .thenReturn(Optional.of(c));

        assertEquals("uuid-1", conversationService.requireOwned("vip01", "uuid-1"));
    }

    @Test
    void requireOwned_rejectsForeignConversation() {
        when(conversationRepository.findByConversationIdAndUserId("uuid-1", "user1"))
                .thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class,
                () -> conversationService.requireOwned("user1", "uuid-1"));
    }

    @Test
    void requireOwned_rejectsBlankId() {
        assertThrows(IllegalArgumentException.class,
                () -> conversationService.requireOwned("user1", "  "));
    }

    @Test
    void create_persistsUuidConversation() {
        when(conversationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var summary = conversationService.create("vip01", "  售前咨询  ");

        assertNotNull(summary.getConversationId());
        assertEquals("vip01", summary.getUserId());
        assertEquals("售前咨询", summary.getTitle());

        ArgumentCaptor<Conversation> captor = ArgumentCaptor.forClass(Conversation.class);
        verify(conversationRepository).save(captor.capture());
        assertEquals(summary.getConversationId(), captor.getValue().getConversationId());
    }

    @Test
    void getOrCreateCurrent_returnsLatest() {
        Conversation older = conversation("old", "vip01");
        older.setUpdatedAt(LocalDateTime.now().minusDays(1));
        Conversation newer = conversation("new", "vip01");
        newer.setUpdatedAt(LocalDateTime.now());
        when(conversationRepository.findByUserIdOrderByUpdatedAtDesc("vip01"))
                .thenReturn(List.of(newer, older));

        assertEquals("new", conversationService.getOrCreateCurrent("vip01").getConversationId());
    }

    private static Conversation conversation(String id, String userId) {
        LocalDateTime now = LocalDateTime.now();
        Conversation c = new Conversation();
        c.setConversationId(id);
        c.setUserId(userId);
        c.setTitle("t");
        c.setCreatedAt(now);
        c.setUpdatedAt(now);
        return c;
    }
}
