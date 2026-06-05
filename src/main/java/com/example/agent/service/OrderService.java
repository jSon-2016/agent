package com.example.agent.service;

import com.example.agent.config.RedisCacheConfig;
import com.example.agent.entity.Order;
import com.example.agent.repository.OrderRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

/**
 * 订单查询服务。
 * <p>
 * 按订单号查询订单实体，结果缓存至 Redis 以降低数据库压力。
 * </p>
 */
@Service
public class OrderService {

    /** 订单数据访问 */
    @Autowired
    private OrderRepository orderRepository;

    /**
     * 根据订单号查询订单（带 Redis 缓存）。
     *
     * @param orderId 订单号
     * @return 订单实体
     * @throws RuntimeException 订单不存在时
     */
    @Cacheable(cacheNames = RedisCacheConfig.CACHE_ORDER, key = "#orderId")
    public Order queryByOrderId(String orderId) {
        return orderRepository.findByOrderId(orderId)
                .orElseThrow(() -> new RuntimeException("订单不存在: " + orderId));
    }
}
