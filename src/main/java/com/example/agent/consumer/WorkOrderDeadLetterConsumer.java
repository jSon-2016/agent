package com.example.agent.consumer;

import com.example.agent.config.RabbitMQConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 死信队列消费者：记录无法处理的工单消息，便于人工介入或后续补偿。
 */
@Component
@Profile("!integration-test")
public class WorkOrderDeadLetterConsumer {

    private static final Logger log = LoggerFactory.getLogger(WorkOrderDeadLetterConsumer.class);

    private final ObjectMapper objectMapper = new ObjectMapper();

    @RabbitListener(queues = RabbitMQConfig.WORK_ORDER_DLQ, ackMode = "AUTO")
    public void handle(Message message) {
        int retryCount = WorkOrderConsumer.extractRetryCount(message);
        String body = message != null && message.getBody() != null
                ? new String(message.getBody())
                : "";
        String summary = summarize(body);
        log.error(
                "工单消息进入死信队列: retryCount={}, summary={}, rawBody={}",
                retryCount,
                summary,
                body);
    }

    private String summarize(String body) {
        if (body == null || body.isBlank()) {
            return "empty-body";
        }
        try {
            var node = objectMapper.readTree(body);
            return "orderId=" + node.path("orderId").asText("?")
                    + ", messageId=" + node.path("messageId").asText("?");
        } catch (Exception e) {
            return "unparseable-json";
        }
    }
}
