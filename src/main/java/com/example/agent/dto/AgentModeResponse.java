package com.example.agent.dto;

import lombok.Data;

/**
 * Agent 运行模式查询响应 DTO。
 * <p>
 * 返回当前 Agent 是否处于思考模式（规划-工具-反思闭环）及对应说明文案。
 * </p>
 */
@Data
public class AgentModeResponse {

    /** HTTP 风格状态码，成功时为 200 */
    private int code;

    /** 是否为思考模式（true=规划-反思闭环，false=快车道） */
    private boolean thinkMode;

    /** 模式说明文案，供前端展示 */
    private String description;

    /**
     * 工厂方法：根据思考模式标志构建响应。
     *
     * @param thinkMode 是否启用思考模式
     * @return 填充完成的 AgentModeResponse
     */
    public static AgentModeResponse of(boolean thinkMode) {
        AgentModeResponse r = new AgentModeResponse();
        r.code = 200;
        r.thinkMode = thinkMode;
        // 根据模式生成对应的中文说明
        r.description = thinkMode
                ? "思考模式：规划 → 工具 → 反思（较慢）"
                : "快车道：知识库直出 + 单次大模型（较快）";
        return r;
    }
}
