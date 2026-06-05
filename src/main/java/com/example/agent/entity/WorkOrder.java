package com.example.agent.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 工单实体。
 * <p>
 * 映射数据库表 {@code t_work_order}，记录用户针对订单提交的售后/申诉工单。
 * </p>
 */
@Data
@Entity
@Table(name = "t_work_order")
public class WorkOrder {

    /** 主键，数据库自增 */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 消息幂等 ID，用于防止重复入库 */
    private String messageId;

    /** 关联的订单 ID */
    private String orderId;

    /** 提交工单的用户 ID */
    private String userId;

    /** 工单原因/申诉说明 */
    private String reason;

    /** 工单状态：PENDING（待处理）、PROCESSING（处理中）、COMPLETED（已完成） */
    private String status;

    /** 工单创建时间 */
    private LocalDateTime createTime;
}
