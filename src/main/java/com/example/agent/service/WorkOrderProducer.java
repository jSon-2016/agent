package com.example.agent.service;



import com.example.agent.config.RabbitMQConfig;

import com.example.agent.config.WorkOrderMqProperties;

import com.example.agent.dto.WorkOrderRequest;

import com.example.agent.exception.WorkOrderMqPublishException;

import org.slf4j.Logger;

import org.slf4j.LoggerFactory;

import org.springframework.amqp.core.MessageDeliveryMode;

import org.springframework.amqp.rabbit.connection.CorrelationData;

import org.springframework.amqp.rabbit.core.RabbitTemplate;

import org.springframework.stereotype.Service;



import java.util.concurrent.TimeUnit;

import java.util.concurrent.TimeoutException;



/**

 * 工单 MQ 消息生产者：持久化消息 + Publisher Confirm + mandatory 路由校验。

 */

@Service

public class WorkOrderProducer {



    private static final Logger log = LoggerFactory.getLogger(WorkOrderProducer.class);



    private final RabbitTemplate rabbitTemplate;

    private final WorkOrderMqProperties mqProperties;



    public WorkOrderProducer(RabbitTemplate rabbitTemplate, WorkOrderMqProperties mqProperties) {

        this.rabbitTemplate = rabbitTemplate;

        this.mqProperties = mqProperties;

    }



    /**

     * 发送工单消息到 MQ，等待 broker confirm 后才返回。

     *

     * @param request 工单请求 DTO

     * @throws WorkOrderMqPublishException confirm 失败或超时

     */

    public void send(WorkOrderRequest request) {

        CorrelationData correlationData = new CorrelationData(request.getMessageId());

        log.info("发送工单到 MQ: exchange={}, routingKey={}, orderId={}, messageId={}",

                RabbitMQConfig.WORK_ORDER_EXCHANGE,

                RabbitMQConfig.WORK_ORDER_ROUTING_KEY,

                request.getOrderId(),

                request.getMessageId());



        rabbitTemplate.convertAndSend(

                RabbitMQConfig.WORK_ORDER_EXCHANGE,

                RabbitMQConfig.WORK_ORDER_ROUTING_KEY,

                request,

                message -> {

                    message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);

                    message.getMessageProperties().setMessageId(request.getMessageId());

                    message.getMessageProperties().setHeader(RabbitMQConfig.RETRY_COUNT_HEADER, 0);

                    return message;

                },

                correlationData);



        waitForConfirm(correlationData, request.getMessageId());

        log.info("工单消息已 confirm: messageId={}", request.getMessageId());

    }



    private void waitForConfirm(CorrelationData correlationData, String messageId) {

        try {

            var confirm = correlationData.getFuture()

                    .get(mqProperties.getPublishConfirmTimeoutSeconds(), TimeUnit.SECONDS);

            if (confirm == null || !confirm.isAck()) {

                String reason = confirm != null ? confirm.getReason() : "null confirm";

                throw new WorkOrderMqPublishException(

                        "工单消息 publish confirm 被拒绝: messageId=" + messageId + ", reason=" + reason);

            }

        } catch (TimeoutException e) {

            throw new WorkOrderMqPublishException(

                    "工单消息 publish confirm 超时: messageId=" + messageId, e);

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            throw new WorkOrderMqPublishException(

                    "工单消息 publish confirm 被中断: messageId=" + messageId, e);

        } catch (Exception e) {

            if (e instanceof WorkOrderMqPublishException w) {

                throw w;

            }

            throw new WorkOrderMqPublishException(

                    "工单消息 publish confirm 失败: messageId=" + messageId, e);

        }

    }

}

