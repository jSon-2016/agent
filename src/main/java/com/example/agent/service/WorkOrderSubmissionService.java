package com.example.agent.service;

import com.example.agent.dto.WorkOrderRequest;
import com.example.agent.entity.WorkOrder;
import com.example.agent.security.SecurityUtils;
import com.example.agent.repository.WorkOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * 工单（退款申请）提交服务。
 * <p>
 * 校验订单存在性与用户权限后，持久化工单记录并通过 MQ 异步投递；
 * 支持 FAILED 状态重试与并发下的幂等处理。
 * </p>
 */
@Service
public class WorkOrderSubmissionService {

    /** 日志记录器 */
    private static final Logger log = LoggerFactory.getLogger(WorkOrderSubmissionService.class);

    /**
     * 活跃工单状态集合。
     * 已成功提交或处理中的工单，同一用户同一订单不可再次申请。
     */
    private static final Set<String> ACTIVE_STATUSES = Set.of("PENDING", "PROCESSING", "COMPLETED");

    /** 工单数据访问 */
    @Autowired
    private WorkOrderRepository workOrderRepository;
    /** MQ 工单消息生产者 */
    @Autowired
    private WorkOrderProducer workOrderProducer;
    /** 订单查询服务 */
    @Autowired
    private OrderService orderService;

    /**
     * 提交退款/工单申请。
     *
     * @param request 工单请求（订单号、原因等）
     * @return 面向用户的操作结果说明
     */
    @Transactional
    public String submit(WorkOrderRequest request) {
        String userId = SecurityUtils.getCurrentUserId();
        if (!StringUtils.hasText(request.getOrderId())) {
            return "请提供有效的订单号后再申请退款，例如：ORD-2024-001。";
        }
        String orderId = request.getOrderId().trim();

        // 校验订单是否存在
        try {
            orderService.queryByOrderId(orderId);
        } catch (Exception e) {
            return "未找到订单号「" + orderId + "」，请核对后重新提交退款申请。";
        }

        Optional<WorkOrder> existing = workOrderRepository.findByUserIdAndOrderId(userId, orderId);
        if (existing.isPresent()) {
            WorkOrder wo = existing.get();
            if (ACTIVE_STATUSES.contains(wo.getStatus())) {
                return friendlyDuplicateMessage(orderId, wo.getStatus());
            }
            // FAILED 状态：允许重试，复用同一条记录
            return retrySubmit(wo, request, userId, orderId);
        }

        return createAndSend(request, userId, orderId);
    }

    /**
     * 对 FAILED 工单重新提交：更新记录并再次发送 MQ。
     *
     * @param wo      已有工单实体
     * @param request 请求体
     * @param userId  当前用户 ID
     * @param orderId 订单号
     * @return 用户提示信息
     */
    private String retrySubmit(WorkOrder wo, WorkOrderRequest request, String userId, String orderId) {
        wo.setMessageId(UUID.randomUUID().toString());
        wo.setReason(request.getReason());
        wo.setStatus("PENDING");
        wo.setCreateTime(LocalDateTime.now());
        workOrderRepository.save(wo);

        request.setMessageId(wo.getMessageId());
        request.setUserId(userId);
        request.setOrderId(orderId);

        if (!sendToMq(request, orderId)) {
            markFailed(wo);
            return "上次提交未成功，本次退款申请仍未能提交，请稍后再试；您可继续发起申请直至成功。";
        }
        return "上次提交未成功，本次退款申请已重新提交，我们将尽快处理。";
    }

    /**
     * 创建新工单记录并发送 MQ。
     *
     * @param request 请求体
     * @param userId  用户 ID
     * @param orderId 订单号
     * @return 用户提示信息
     */
    private String createAndSend(WorkOrderRequest request, String userId, String orderId) {
        String messageId = UUID.randomUUID().toString();
        WorkOrder wo = new WorkOrder();
        wo.setMessageId(messageId);
        wo.setOrderId(orderId);
        wo.setUserId(userId);
        wo.setReason(request.getReason());
        wo.setStatus("PENDING");
        wo.setCreateTime(LocalDateTime.now());

        try {
            workOrderRepository.save(wo);
        } catch (DataIntegrityViolationException e) {
            // 并发下可能已被其它请求插入，回查并返回友好提示
            return workOrderRepository.findByUserIdAndOrderId(userId, orderId)
                    .filter(w -> ACTIVE_STATUSES.contains(w.getStatus()))
                    .map(w -> friendlyDuplicateMessage(orderId, w.getStatus()))
                    .orElse("系统繁忙，请稍后重试退款申请。");
        }

        request.setMessageId(messageId);
        request.setUserId(userId);
        request.setOrderId(orderId);

        if (!sendToMq(request, orderId)) {
            markFailed(wo);
            return "退款申请提交失败，可能是网络繁忙，请您稍后重试；在成功提交之前，您可以重复发起申请。";
        }
        return "退款申请已提交成功，我们将尽快处理。同一订单无需再次申请退款。";
    }

    /**
     * 将工单请求发送至 RabbitMQ。
     *
     * @param request 工单请求
     * @param orderId 订单号（用于日志）
     * @return 发送成功返回 true
     */
    private boolean sendToMq(WorkOrderRequest request, String orderId) {
        try {
            workOrderProducer.send(request);
            return true;
        } catch (Exception e) {
            log.error("工单消息发送 MQ 失败: orderId={}", orderId, e);
            return false;
        }
    }

    /**
     * 将工单标记为 FAILED 并持久化。
     *
     * @param wo 工单实体
     */
    private void markFailed(WorkOrder wo) {
        wo.setStatus("FAILED");
        workOrderRepository.save(wo);
    }

    /**
     * 生成重复提交时的友好提示文案。
     *
     * @param orderId 订单号
     * @param status  当前工单状态码
     * @return 提示文本
     */
    private String friendlyDuplicateMessage(String orderId, String status) {
        String statusText = switch (status) {
            case "PENDING" -> "待处理";
            case "PROCESSING" -> "处理中";
            case "COMPLETED" -> "已完成";
            default -> status;
        };
        return "您已为订单「" + orderId + "」提交过退款申请，当前状态为「" + statusText
                + "」，无需重复提交。如需查询进度请联系客服。";
    }
}
