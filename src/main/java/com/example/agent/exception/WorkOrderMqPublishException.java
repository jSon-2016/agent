package com.example.agent.exception;

/**
 * 工单消息投递 MQ 失败（confirm nack、超时或未路由）。
 */
public class WorkOrderMqPublishException extends RuntimeException {

    public WorkOrderMqPublishException(String message) {
        super(message);
    }

    public WorkOrderMqPublishException(String message, Throwable cause) {
        super(message, cause);
    }
}
