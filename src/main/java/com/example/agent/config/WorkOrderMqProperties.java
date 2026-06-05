package com.example.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 工单 MQ 可靠性相关配置。
 */
@ConfigurationProperties(prefix = "agent.workorder.mq")
public class WorkOrderMqProperties {

    /** 消费失败后的最大重试次数（超过后进入死信队列） */
    private int maxConsumeRetries = 3;

    /** 生产者等待 broker confirm 的超时秒数 */
    private int publishConfirmTimeoutSeconds = 5;

    public int getMaxConsumeRetries() {
        return maxConsumeRetries;
    }

    public void setMaxConsumeRetries(int maxConsumeRetries) {
        this.maxConsumeRetries = maxConsumeRetries;
    }

    public int getPublishConfirmTimeoutSeconds() {
        return publishConfirmTimeoutSeconds;
    }

    public void setPublishConfirmTimeoutSeconds(int publishConfirmTimeoutSeconds) {
        this.publishConfirmTimeoutSeconds = publishConfirmTimeoutSeconds;
    }
}
