package com.example.agent.tools;

import com.example.agent.dto.WorkOrderRequest;
import com.example.agent.service.PermissionChecker;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Agent 工具集（Spring AI Tool 入口）。
 * <p>
 * 供大模型在 ReAct 循环中通过 {@link Tool} 注解自动调用的业务能力封装，
 * 包括订单查询、工单创建、知识库检索。每个工具调用前会经 {@link PermissionChecker} 校验权限。
 * 实际业务逻辑委托给 {@link AgentToolsDelegate} 执行。
 * </p>
 */
@Component
public class AgentTools {

    /** 权限校验器，校验登录状态及工具级权限 */
    @Autowired
    private PermissionChecker permissionChecker;

    /** 工具委托类，封装具体业务实现 */
    @Autowired
    private AgentToolsDelegate delegate;

    /**
     * 根据订单号查询订单详情。
     * <p>当用户询问订单状态、物流、金额时由模型调用。</p>
     *
     * @param orderId 订单号
     * @return 格式化的订单信息字符串
     */
    @Tool(description = "根据订单号查询订单详情。当用户询问订单状态、物流、金额时调用。")
    public String queryOrder(@ToolParam(description = "订单号") String orderId) {
        permissionChecker.requireLoggedIn();
        return delegate.queryOrder(orderId);
    }

    /**
     * 创建售后工单。
     * <p>
     * 当用户要求退款、投诉、报修时调用；
     * 同一用户同一订单仅可成功提交一次，重复调用会返回已提交提示。
     * </p>
     *
     * @param request 工单请求，包含 orderId、原因等
     * @return 提交结果描述
     */
    @Tool(description = "创建售后工单，当用户要求退款、投诉、报修时调用。同一用户同一订单仅可成功提交一次；若返回提示已提交过则勿重复调用。")
    public String createWorkOrder(@ToolParam(description = "工单请求，包含orderId、原因") WorkOrderRequest request) {
        permissionChecker.requirePermission("createWorkOrder");
        return delegate.createWorkOrder(request);
    }

    /**
     * 检索售后知识库。
     * <p>
     * 用户咨询退货政策、保修、退款到账、运费、快递、寄回方式、物流等问题时必须调用，
     * 回答须以本工具返回内容为准。
     * </p>
     *
     * @param question 用户问题原文
     * @return 知识库检索结果或相关提示
     */
    @Tool(description = "检索售后知识库。用户咨询退货政策、保修、退款到账、运费、发什么快递、寄回方式、物流等问题时必须调用，回答须以本工具返回内容为准。")
    public String searchKnowledge(@ToolParam(description = "用户问题原文") String question) {
        permissionChecker.requireLoggedIn();
        return delegate.searchKnowledge(question);
    }
}
