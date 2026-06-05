package com.example.agent.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * RabbitMQ 消息队列配置：持久化交换机/队列、死信队列、生产者 Confirm 与 mandatory 回退。
 */
@Configuration
@Profile("!integration-test")
@EnableConfigurationProperties(WorkOrderMqProperties.class)
public class RabbitMQConfig {

    private static final Logger log = LoggerFactory.getLogger(RabbitMQConfig.class);

    /** 工单消息交换机 */
    public static final String WORK_ORDER_EXCHANGE = "workorder.exchange";
    /** 工单业务队列 */
    public static final String WORK_ORDER_QUEUE = "workorder.queue";
    /** 工单创建路由键 */
    public static final String WORK_ORDER_ROUTING_KEY = "workorder.create";

    /** 死信交换机 */
    public static final String WORK_ORDER_DLX = "workorder.dlx";
    /** 死信队列 */
    public static final String WORK_ORDER_DLQ = "workorder.dlq";
    /** 死信路由键 */
    public static final String WORK_ORDER_DLQ_ROUTING_KEY = "workorder.dlq";

    /** 消费重试计数 header（由消费者 republish 时递增） */
    public static final String RETRY_COUNT_HEADER = "x-retry-count";

    @Bean
    public DirectExchange workOrderExchange() {
        return ExchangeBuilder.directExchange(WORK_ORDER_EXCHANGE).durable(true).build();
    }

    @Bean
    public DirectExchange workOrderDeadLetterExchange() {
        return ExchangeBuilder.directExchange(WORK_ORDER_DLX).durable(true).build();
    }

    @Bean
    public Queue workOrderDeadLetterQueue() {
        return QueueBuilder.durable(WORK_ORDER_DLQ).build();
    }

    @Bean
    public Binding workOrderDeadLetterBinding() {
        return BindingBuilder.bind(workOrderDeadLetterQueue())
                .to(workOrderDeadLetterExchange())
                .with(WORK_ORDER_DLQ_ROUTING_KEY);
    }

    /**
     * 业务队列：持久化 + 死信转发 + 长度上限。
     */
    @Bean
    public Queue workOrderQueue() {
        return QueueBuilder.durable(WORK_ORDER_QUEUE)
                .deadLetterExchange(WORK_ORDER_DLX)
                .deadLetterRoutingKey(WORK_ORDER_DLQ_ROUTING_KEY)
                .maxLength(5000)
                .build();
    }

    @Bean
    public Binding workOrderBinding() {
        return BindingBuilder.bind(workOrderQueue())
                .to(workOrderExchange())
                .with(WORK_ORDER_ROUTING_KEY);
    }

    @Bean
    public Jackson2JsonMessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                         Jackson2JsonMessageConverter messageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter);
        template.setMandatory(true);

        template.setConfirmCallback((CorrelationData correlationData, boolean ack, String cause) -> {
            if (correlationData == null) {
                return;
            }
            if (ack) {
                log.debug("MQ publish confirm ack: correlationId={}", correlationData.getId());
            } else {
                log.error("MQ publish confirm nack: correlationId={}, cause={}",
                        correlationData.getId(), cause);
            }
        });

        template.setReturnsCallback(returned -> log.error(
                "MQ message returned (unroutable): exchange={}, routingKey={}, replyCode={}, replyText={}, message={}",
                returned.getExchange(),
                returned.getRoutingKey(),
                returned.getReplyCode(),
                returned.getReplyText(),
                returned.getMessage()));

        return template;
    }
}
