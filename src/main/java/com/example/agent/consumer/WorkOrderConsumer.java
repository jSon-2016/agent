package com.example.agent.consumer;

import com.example.agent.config.RabbitMQConfig;
import com.example.agent.config.WorkOrderMqProperties;
import com.example.agent.dto.WorkOrderRequest;
import com.example.agent.entity.WorkOrder;
import com.example.agent.repository.WorkOrderRepository;
import com.example.agent.service.WorkOrderService;
import com.rabbitmq.client.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 工单消息消费者：手动 ack、有限重试、超限进入死信队列。
 * <p>
 * 正常流程：提交服务已落库 PENDING → 本消费者异步将状态推进为 PROCESSING。
 * </p>
 */
@Component
@Profile("!integration-test")
public class WorkOrderConsumer {

    private static final Logger log = LoggerFactory.getLogger(WorkOrderConsumer.class);

    @Autowired
    private WorkOrderService workOrderService;

    @Autowired
    private WorkOrderRepository workOrderRepository;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private WorkOrderMqProperties mqProperties;

    @RabbitListener(queues = RabbitMQConfig.WORK_ORDER_QUEUE, ackMode = "MANUAL")
    public void handle(WorkOrderRequest request,
                       Message message,
                       Channel channel,
                       @Header(AmqpHeaders.DELIVERY_TAG) long tag) throws IOException {
        int retryCount = extractRetryCount(message);
        log.info("收到工单消息: orderId={}, userId={}, messageId={}, retryCount={}",
                request.getOrderId(), request.getUserId(), request.getMessageId(), retryCount);
        try {
            processMessage(request);
            channel.basicAck(tag, false);
        } catch (Exception e) {
            handleFailure(request, message, channel, tag, retryCount, e);
        }
    }

    private void processMessage(WorkOrderRequest request) {
        Optional<WorkOrder> existingByMessageId = workOrderRepository.findByMessageId(request.getMessageId());
        if (existingByMessageId.isPresent()) {
            advanceStatus(existingByMessageId.get());
            return;
        }

        Optional<WorkOrder> existingByUserOrder = workOrderRepository.findByUserIdAndOrderId(
                request.getUserId(), request.getOrderId());
        if (existingByUserOrder.isPresent()) {
            advanceStatus(existingByUserOrder.get());
            return;
        }

        WorkOrder wo = new WorkOrder();
        wo.setMessageId(request.getMessageId());
        wo.setOrderId(request.getOrderId());
        wo.setUserId(request.getUserId());
        wo.setReason(request.getReason());
        wo.setStatus("PENDING");
        wo.setCreateTime(LocalDateTime.now());
        workOrderService.save(wo);
        advanceStatus(wo);
    }

    /**
     * 异步受理：PENDING → PROCESSING；已处理则幂等跳过。
     */
    private void advanceStatus(WorkOrder wo) {
        if ("PENDING".equals(wo.getStatus())) {
            wo.setStatus("PROCESSING");
            workOrderRepository.save(wo);
            log.info("工单异步受理: orderId={}, id={}", wo.getOrderId(), wo.getId());
            return;
        }
        log.info("工单已处理，跳过: orderId={}, status={}", wo.getOrderId(), wo.getStatus());
    }

    private void handleFailure(WorkOrderRequest request,
                               Message message,
                               Channel channel,
                               long tag,
                               int retryCount,
                               Exception e) throws IOException {
        int maxRetries = mqProperties.getMaxConsumeRetries();
        if (retryCount >= maxRetries) {
            log.error("工单消费失败且已达最大重试 {} 次，进入死信队列: orderId={}, messageId={}",
                    maxRetries, request.getOrderId(), request.getMessageId(), e);
            channel.basicNack(tag, false, false);
            return;
        }

        int nextRetry = retryCount + 1;
        log.warn("工单消费失败，准备第 {} 次重试（最多 {}）: orderId={}, messageId={}",
                nextRetry, maxRetries, request.getOrderId(), request.getMessageId(), e);
        try {
            republishWithRetry(request, nextRetry);
            channel.basicAck(tag, false);
        } catch (Exception republishEx) {
            log.error("工单重投失败，原消息 requeue: orderId={}, messageId={}",
                    request.getOrderId(), request.getMessageId(), republishEx);
            channel.basicNack(tag, false, true);
        }
    }

    private void republishWithRetry(WorkOrderRequest request, int retryCount) {
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.WORK_ORDER_EXCHANGE,
                RabbitMQConfig.WORK_ORDER_ROUTING_KEY,
                request,
                msg -> {
                    msg.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                    msg.getMessageProperties().setMessageId(request.getMessageId());
                    msg.getMessageProperties().setHeader(RabbitMQConfig.RETRY_COUNT_HEADER, retryCount);
                    return msg;
                });
    }

    static int extractRetryCount(Message message) {
        if (message == null || message.getMessageProperties() == null) {
            return 0;
        }
        Object header = message.getMessageProperties().getHeaders().get(RabbitMQConfig.RETRY_COUNT_HEADER);
        if (header instanceof Number number) {
            return number.intValue();
        }
        if (header instanceof String s) {
            try {
                return Integer.parseInt(s);
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        return 0;
    }
}
