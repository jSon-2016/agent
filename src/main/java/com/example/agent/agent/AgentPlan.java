package com.example.agent.agent;

import java.util.List;

/**
 * Agent 规划阶段输出记录。
 * <p>
 * 由规划器大模型以 JSON 形式返回，描述本轮要达成的目标、执行步骤与成功标准。
 * </p>
 *
 * @param goal             本轮用户目标描述
 * @param steps            有序执行步骤列表
 * @param successCriteria  判定任务完成的 success criteria 文本
 */
public record AgentPlan(
        String goal,
        List<String> steps,
        String successCriteria
) {
}
