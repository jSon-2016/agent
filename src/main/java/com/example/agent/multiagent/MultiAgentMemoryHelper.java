package com.example.agent.multiagent;

import com.example.agent.agent.AgentPlan;
import com.example.agent.agent.AgentReflection;
import com.example.agent.agent.AgentWorkingMemoryStore;
import org.springframework.util.StringUtils;

/**
 * 多 Agent 工作记忆读写与格式化工具。
 */
public final class MultiAgentMemoryHelper {

    private MultiAgentMemoryHelper() {
    }

    public static String formatKnowledgeBlock(java.util.List<com.example.agent.dto.KnowledgeHit> hits) {
        if (hits == null || hits.isEmpty()) {
            return "（未命中知识库，执行阶段必须调用 searchKnowledge）";
        }
        return hits.stream()
                .map(h -> "- " + h.getContent())
                .collect(java.util.stream.Collectors.joining("\n"));
    }

    public static String buildInitialMemory(String priorMemory, AgentPlan plan, String knowledgeBlock, boolean toolTask) {
        StringBuilder sb = new StringBuilder();
        if (StringUtils.hasText(priorMemory)) {
            sb.append("【会话工作记忆】\n").append(priorMemory).append("\n");
        }
        if (!toolTask) {
            sb.append("【预检索知识库原文】\n").append(knowledgeBlock).append("\n");
        } else {
            sb.append("【任务类型】查单/工单（以工具返回为准，勿用 FAQ 替代）\n");
        }
        sb.append("【本轮计划】\n目标：").append(plan.goal())
                .append("\n步骤：").append(String.join("；", plan.steps()))
                .append("\n成功标准：").append(plan.successCriteria());
        return sb.toString();
    }

    public static String appendSection(String memory, String title, String content) {
        return memory + "\n\n【" + title + "】\n" + content;
    }

    public static String blankToNone(String s) {
        return StringUtils.hasText(s) ? s : "（无）";
    }

    public static void persistMemory(AgentWorkingMemoryStore store,
                                     String conversationId,
                                     AgentPlan plan,
                                     String workingMemory,
                                     AgentReflection reflection,
                                     String finalAnswer) {
        String summary = """
                最近目标：%s
                最近结论：%s（satisfied=%s）
                最终答复摘要：%s
                """.formatted(
                plan.goal(),
                reflection != null ? reflection.reason() : "",
                reflection != null && reflection.satisfied(),
                truncate(finalAnswer, 500));
        store.save(conversationId, summary + "\n" + truncate(workingMemory, 1500));
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
