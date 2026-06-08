package com.example.agent.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AgentChatStreamServiceTest {

    @Test
    void splitChunks_groupsText() {
        var chunks = AgentChatStreamService.splitChunks("你好世界123456", 4);
        assertEquals(3, chunks.size());
        assertEquals("你好世界", chunks.get(0));
        assertEquals("1234", chunks.get(1));
        assertEquals("56", chunks.get(2));
    }
}
