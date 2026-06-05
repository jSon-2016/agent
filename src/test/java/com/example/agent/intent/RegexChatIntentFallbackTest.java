package com.example.agent.intent;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class RegexChatIntentFallbackTest {

    @Test
    void orderQuery_isTool() {
        assertEquals(ChatIntentType.TOOL, RegexChatIntentFallback.classify("查订单 ORD-2024-001"));
    }

    @Test
    void refund_isTool() {
        assertEquals(ChatIntentType.TOOL, RegexChatIntentFallback.classify("我要申请退款"));
    }

    @Test
    void policy_isFaq() {
        assertEquals(ChatIntentType.FAQ, RegexChatIntentFallback.classify("退货政策是什么"));
    }

    @Test
    void blank_isFaq() {
        assertFalse(RegexChatIntentFallback.classify("  ").needsTools());
    }
}
