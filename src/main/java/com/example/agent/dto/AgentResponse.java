package com.example.agent.dto;

import lombok.Data;

/**
 * Agent 通用响应 DTO。
 * <p>
 * 统一的 API 响应包装，包含状态码与业务数据字符串。
 * </p>
 */
@Data
public class AgentResponse {

    /** HTTP 风格状态码，成功时为 200 */
    private int code;

    /** 响应业务数据（通常为 Agent 回复文本或提示信息） */
    private String data;

    /**
     * 工厂方法：构建成功响应。
     *
     * @param data 响应数据内容
     * @return code=200 的 AgentResponse
     */
    public static AgentResponse success(String data) {
        AgentResponse r = new AgentResponse();
        r.code = 200;
        r.data = data;
        return r;
    }
}
