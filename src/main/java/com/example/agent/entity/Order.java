package com.example.agent.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单实体。
 * <p>
 * 映射数据库表 {@code t_order}，存储用户订单的基本信息、金额、状态及物流信息。
 * </p>
 */
@Data
@Entity
@Table(name = "t_order")
public class Order {

    /** 主键，数据库自增 */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 业务订单号（对外展示的唯一标识） */
    private String orderId;

    /** 下单用户 ID */
    private String userId;

    /** 订单金额 */
    private BigDecimal amount;

    /** 订单状态：PAID（已支付）、SHIPPED（已发货）、DELIVERED（已签收） */
    private String status;

    /** 物流信息（快递公司、运单号等） */
    private String logistics;

    /** 订单创建时间 */
    private LocalDateTime createdAt;
}
