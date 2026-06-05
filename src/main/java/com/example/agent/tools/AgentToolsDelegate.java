package com.example.agent.tools;

import com.example.agent.dto.WorkOrderRequest;
import com.example.agent.entity.Order;
import com.example.agent.service.OrderService;
import com.example.agent.service.RAGService;
import com.example.agent.service.WorkOrderSubmissionService;
import com.example.agent.rag.RagMetricsContext;
import com.example.agent.rag.RagRetrievalSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Agent 工具业务委托类。
 * <p>
 * 承载 {@link AgentTools} 中各 Tool 方法的实际业务实现，
 * 与 Spring AI 注解层分离，便于单元测试与逻辑复用。
 * </p>
 */
@Component
public class AgentToolsDelegate {

    /** 订单查询服务 */
    @Autowired
    private OrderService orderService;

    /** 工单提交服务，负责 MQ 发送与幂等校验 */
    @Autowired
    private WorkOrderSubmissionService workOrderSubmissionService;

    /** RAG 知识库检索服务 */
    @Autowired
    private RAGService ragService;

    /**
     * 查询订单并格式化为可读字符串。
     *
     * @param orderId 订单号
     * @return 包含订单号、状态、金额、物流的格式化文本
     */
    public String queryOrder(String orderId) {
        Order order = orderService.queryByOrderId(orderId);
        return String.format("订单号：%s，状态：%s，金额：%s，物流：%s",
                order.getOrderId(), order.getStatus(), order.getAmount(), order.getLogistics());
    }

    /**
     * 提交售后工单。
     *
     * @param request 工单请求体
     * @return 提交结果描述（成功或幂等提示）
     */
    public String createWorkOrder(WorkOrderRequest request) {
        return workOrderSubmissionService.submit(request);
    }

    /**
     * 检索知识库并返回相关内容。
     *
     * @param question 用户问题
     * @return 知识库检索结果文本
     */
    public String searchKnowledge(String question) {
        return RagMetricsContext.callWith(RagRetrievalSource.TOOL, () -> ragService.search(question));
    }
}
