package com.example.agent.dto;

import lombok.Data;

/**
 * 工单创建请求 DTO。
 * <p>
 * 通过 RabbitMQ 或 API 提交工单时使用，包含幂等键、关联订单及申诉原因。
 * </p>
 */
@Data
public class WorkOrderRequest {

    /** 消息幂等 ID，防止重复创建工单 */
    private String messageId;

    /** 关联的订单 ID */
    private String orderId;

    /** 提交工单的用户 ID */
    private String userId;

    /** 工单原因/申诉说明 */
    private String reason;
}
