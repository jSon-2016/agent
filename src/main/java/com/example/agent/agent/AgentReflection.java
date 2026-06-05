package com.example.agent.agent;

/**
 * Agent 反思阶段输出记录。
 * <p>
 * 由反思器大模型以 JSON 形式返回，表示本轮执行是否满足成功标准及后续调整建议。
 * </p>
 *
 * @param satisfied   是否达成成功标准
 * @param reason      评估理由说明
 * @param revisedPlan 未达成时的修订计划步骤（可为 null）
 * @param finalAnswer 达成时基于知识库的终稿答复（可为 null）
 */
public record AgentReflection(
        boolean satisfied,
        String reason,
        String revisedPlan,
        String finalAnswer
) {
}
