package com.example.agent.service;

import com.example.agent.dto.WorkOrderRequest;
import com.example.agent.entity.Order;
import com.example.agent.entity.WorkOrder;
import com.example.agent.repository.WorkOrderRepository;
import com.example.agent.security.SecurityUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkOrderSubmissionServiceTest {

    private static final String USER_ID = "vip01";
    private static final String ORDER_ID = "ORD-2024-001";

    @Mock
    private WorkOrderRepository workOrderRepository;
    @Mock
    private WorkOrderProducer workOrderProducer;
    @Mock
    private OrderService orderService;

    @InjectMocks
    private WorkOrderSubmissionService submissionService;

    private MockedStatic<SecurityUtils> securityUtils;

    @BeforeEach
    void setUp() {
        securityUtils = mockStatic(SecurityUtils.class);
        securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(USER_ID);
    }

    @AfterEach
    void tearDown() {
        securityUtils.close();
    }

    @Test
    void submit_missingOrderId_returnsHint() {
        WorkOrderRequest req = new WorkOrderRequest();
        req.setOrderId("");

        String msg = submissionService.submit(req);

        assertTrue(msg.contains("订单号"));
        verify(orderService, never()).queryByOrderId(any());
    }

    @Test
    void submit_orderNotFound_returnsFriendlyMessage() {
        WorkOrderRequest req = request(ORDER_ID, "质量问题");
        when(orderService.queryByOrderId(ORDER_ID)).thenThrow(new RuntimeException("不存在"));

        String msg = submissionService.submit(req);

        assertTrue(msg.contains("未找到订单号"));
    }

    @Test
    void submit_duplicateActiveStatus_returnsDuplicateMessage() {
        WorkOrderRequest req = request(ORDER_ID, "退款");
        when(orderService.queryByOrderId(ORDER_ID)).thenReturn(sampleOrder());
        WorkOrder existing = new WorkOrder();
        existing.setStatus("PENDING");
        when(workOrderRepository.findByUserIdAndOrderId(USER_ID, ORDER_ID))
                .thenReturn(Optional.of(existing));

        String msg = submissionService.submit(req);

        assertTrue(msg.contains("无需重复提交"));
        verify(workOrderProducer, never()).send(any());
    }

    @Test
    void submit_success_persistsAndSendsMq() {
        WorkOrderRequest req = request(ORDER_ID, "商品损坏");
        when(orderService.queryByOrderId(ORDER_ID)).thenReturn(sampleOrder());
        when(workOrderRepository.findByUserIdAndOrderId(USER_ID, ORDER_ID))
                .thenReturn(Optional.empty());
        when(workOrderRepository.save(any(WorkOrder.class))).thenAnswer(inv -> inv.getArgument(0));

        String msg = submissionService.submit(req);

        assertTrue(msg.contains("提交成功"));
        verify(workOrderProducer).send(req);
        verify(workOrderRepository).save(any(WorkOrder.class));
    }

    @Test
    void submit_mqFailure_marksFailed() {
        WorkOrderRequest req = request(ORDER_ID, "退款");
        when(orderService.queryByOrderId(ORDER_ID)).thenReturn(sampleOrder());
        when(workOrderRepository.findByUserIdAndOrderId(USER_ID, ORDER_ID))
                .thenReturn(Optional.empty());
        when(workOrderRepository.save(any(WorkOrder.class))).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("mq down")).when(workOrderProducer).send(any());

        String msg = submissionService.submit(req);

        assertTrue(msg.contains("提交失败") || msg.contains("未能提交"));
        verify(workOrderRepository, org.mockito.Mockito.atLeastOnce()).save(any(WorkOrder.class));
    }

    @Test
    void submit_retryFailedWorkOrder_resubmits() {
        WorkOrderRequest req = request(ORDER_ID, "再次申请");
        when(orderService.queryByOrderId(ORDER_ID)).thenReturn(sampleOrder());
        WorkOrder failed = new WorkOrder();
        failed.setStatus("FAILED");
        failed.setOrderId(ORDER_ID);
        failed.setUserId(USER_ID);
        when(workOrderRepository.findByUserIdAndOrderId(USER_ID, ORDER_ID))
                .thenReturn(Optional.of(failed));
        when(workOrderRepository.save(any(WorkOrder.class))).thenAnswer(inv -> inv.getArgument(0));

        String msg = submissionService.submit(req);

        assertTrue(msg.contains("重新提交"));
        verify(workOrderProducer).send(req);
    }

    @Test
    void submit_concurrentDuplicate_handlesIntegrityViolation() {
        WorkOrderRequest req = request(ORDER_ID, "并发");
        when(orderService.queryByOrderId(ORDER_ID)).thenReturn(sampleOrder());
        when(workOrderRepository.findByUserIdAndOrderId(USER_ID, ORDER_ID))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(activeWorkOrder("PROCESSING")));
        when(workOrderRepository.save(any(WorkOrder.class)))
                .thenThrow(new DataIntegrityViolationException("dup"));

        String msg = submissionService.submit(req);

        assertTrue(msg.contains("无需重复提交") || msg.contains("处理中"));
    }

    private static WorkOrderRequest request(String orderId, String reason) {
        WorkOrderRequest req = new WorkOrderRequest();
        req.setOrderId(orderId);
        req.setReason(reason);
        return req;
    }

    private static Order sampleOrder() {
        Order o = new Order();
        o.setOrderId(ORDER_ID);
        o.setUserId(USER_ID);
        o.setAmount(new BigDecimal("299.99"));
        o.setStatus("PAID");
        o.setCreatedAt(LocalDateTime.now());
        return o;
    }

    private static WorkOrder activeWorkOrder(String status) {
        WorkOrder wo = new WorkOrder();
        wo.setStatus(status);
        wo.setOrderId(ORDER_ID);
        wo.setUserId(USER_ID);
        return wo;
    }
}
