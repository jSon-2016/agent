package com.example.agent.repository;

import com.example.agent.entity.WorkOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * 工单数据访问接口。
 * <p>
 * 提供工单实体的 CRUD 及按用户+订单、消息 ID 的查询能力。
 * </p>
 */
public interface WorkOrderRepository extends JpaRepository<WorkOrder, Long> {

    /**
     * 根据用户 ID 与订单 ID 查询工单。
     * <p>
     * 用于校验同一用户对同一订单是否已存在工单，避免重复创建。
     * </p>
     *
     * @param userId  用户 ID
     * @param orderId 订单 ID
     * @return 匹配的工单，不存在时为空 Optional
     */
    Optional<WorkOrder> findByUserIdAndOrderId(String userId, String orderId);

    /**
     * 根据消息幂等 ID 查询工单。
     * <p>
     * 用于 MQ 消费端幂等校验，防止重复处理同一条消息。
     * </p>
     *
     * @param messageId 消息幂等 ID
     * @return 匹配的工单，不存在时为空 Optional
     */
    Optional<WorkOrder> findByMessageId(String messageId);
}
