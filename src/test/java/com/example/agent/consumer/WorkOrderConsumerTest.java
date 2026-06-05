package com.example.agent.consumer;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WorkOrderConsumerTest {

    @Test
    void extractRetryCount_missingHeader_returnsZero() {
        assertEquals(0, WorkOrderConsumer.extractRetryCount(new Message(new byte[0], new MessageProperties())));
    }

    @Test
    void extractRetryCount_integerHeader() {
        MessageProperties props = new MessageProperties();
        props.setHeader("x-retry-count", 2);
        assertEquals(2, WorkOrderConsumer.extractRetryCount(new Message(new byte[0], props)));
    }

    @Test
    void extractRetryCount_stringHeader() {
        MessageProperties props = new MessageProperties();
        props.setHeader("x-retry-count", "3");
        assertEquals(3, WorkOrderConsumer.extractRetryCount(new Message(new byte[0], props)));
    }
}
