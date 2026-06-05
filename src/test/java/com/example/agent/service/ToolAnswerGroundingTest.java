package com.example.agent.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ToolAnswerGroundingTest {

    private final ToolAnswerGrounding grounding = new ToolAnswerGrounding();

    @Test
    void looksLikeToolAnswer_orderQuery() {
        assertTrue(grounding.looksLikeToolAnswer(
                "订单号 ORD-2024-001 的状态为已支付，金额为 299.99 元，物流单号为 SF1234567890。"));
    }

    @Test
    void looksLikeGenericLogisticsFaq_detectsKnowledgeSnippet() {
        assertTrue(grounding.looksLikeGenericLogisticsFaq(
                "您好，您可提供订单号，可在订单详情查看物流轨迹；发货后一般24小时内更新首条物流信息。"));
    }

    @Test
    void isConsistentWithToolTask_rejectsFaqWhenOrderIdProvided() {
        String question = "帮我查订单 ORD-2024-001";
        String faq = "请提供订单号，可在订单详情查看物流轨迹";
        assertFalse(grounding.isConsistentWithToolTask(question, faq, ""));
    }

    @Test
    void isConsistentWithToolTask_acceptsToolResult() {
        String question = "帮我查订单 ORD-2024-001";
        String toolReply = "订单号：ORD-2024-001，状态：PAID，金额：299.99，物流：SF1234567890";
        assertTrue(grounding.isConsistentWithToolTask(question, toolReply, "queryOrder 返回"));
    }
}
