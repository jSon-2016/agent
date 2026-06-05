package com.example.agent.repository;

import com.example.agent.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

/**
 * 订单数据访问接口。
 * <p>
 * 提供订单实体的 CRUD 及按业务订单号查询能力。
 * </p>
 */
public interface OrderRepository extends JpaRepository<Order, Long> {

    /**
     * 根据业务订单号查询订单。
     * <p>
     * Agent 查单工具及工单关联校验时使用。
     * </p>
     *
     * @param orderId 业务订单号
     * @return 匹配的订单，不存在时为空 Optional
     */
    Optional<Order> findByOrderId(String orderId);
}
