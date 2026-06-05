package com.example.agent.consumer;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class WorkOrderDeadLetterConsumerTest {

    @Test
    void handle_logsWithoutThrowing() {
        WorkOrderDeadLetterConsumer consumer = new WorkOrderDeadLetterConsumer();
        MessageProperties props = new MessageProperties();
        props.setHeader("x-retry-count", 3);
        Message message = new Message("{\"orderId\":\"ORD-1\"}".getBytes(StandardCharsets.UTF_8), props);
        assertDoesNotThrow(() -> consumer.handle(message));
    }
}
