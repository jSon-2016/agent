package com.example.agent.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Agent 大模型 JSON 输出解析器。
 * <p>
 * 从规划器/反思器返回的原始文本中提取 JSON（支持 markdown 代码块包裹），
 * 解析为 {@link AgentPlan} 或 {@link AgentReflection}；解析失败时返回合理默认值。
 * </p>
 */
public final class AgentJsonParser {

    /** Jackson 对象映射器 */
    private static final ObjectMapper MAPPER = new ObjectMapper();
    /** 匹配 ```json ... ``` 代码块的正则 */
    private static final Pattern JSON_BLOCK = Pattern.compile("```(?:json)?\\s*([\\s\\S]*?)```", Pattern.CASE_INSENSITIVE);

    /** 私有构造，禁止实例化 */
    private AgentJsonParser() {
    }

    /**
     * 解析规划器输出的 JSON 为 AgentPlan。
     *
     * @param raw 模型原始输出
     * @return 解析成功返回计划，失败返回默认三步计划
     */
    public static AgentPlan parsePlan(String raw) {
        JsonNode node = parseNode(raw);
        if (node == null) {
            return new AgentPlan("回答用户问题", List.of("理解问题", "调用必要工具", "组织回复"), "用户得到准确完整答复");
        }
        List<String> steps = new ArrayList<>();
        if (node.has("steps") && node.get("steps").isArray()) {
            node.get("steps").forEach(s -> steps.add(s.asText()));
        }
        if (steps.isEmpty()) {
            steps.add("分析用户意图并调用工具");
            steps.add("依据工具结果作答");
        }
        String goal = text(node, "goal", "回答用户问题");
        String criteria = text(node, "successCriteria", "用户问题被准确解决");
        return new AgentPlan(goal, List.copyOf(steps), criteria);
    }

    /**
     * 解析反思器输出的 JSON 为 AgentReflection。
     *
     * @param raw 模型原始输出
     * @return 解析成功返回反思结果，失败返回 satisfied=true 的兜底结构
     */
    public static AgentReflection parseReflection(String raw) {
        JsonNode node = parseNode(raw);
        if (node == null) {
            return new AgentReflection(true, "无法解析反思结果，采用当前回复", null, null);
        }
        boolean satisfied = node.path("satisfied").asBoolean(false);
        String reason = text(node, "reason", "");
        String revisedPlan = text(node, "revisedPlan", null);
        String finalAnswer = text(node, "finalAnswer", null);
        // 兼容 snake_case 字段名
        if (!StringUtils.hasText(finalAnswer)) {
            finalAnswer = text(node, "final_answer", null);
        }
        return new AgentReflection(satisfied, reason, revisedPlan, finalAnswer);
    }

    /**
     * 将原始文本解析为 JsonNode。
     *
     * @param raw 原始输出
     * @return 解析成功返回节点，否则 null
     */
    private static JsonNode parseNode(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        String json = extractJson(raw.trim());
        try {
            return MAPPER.readTree(json);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 从文本中提取 JSON 字符串：优先 markdown 代码块，否则首尾大括号区间。
     *
     * @param raw 原始文本
     * @return 提取出的 JSON 片段
     */
    private static String extractJson(String raw) {
        Matcher matcher = JSON_BLOCK.matcher(raw);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return raw.substring(start, end + 1);
        }
        return raw;
    }

    /**
     * 安全读取 JSON 字符串字段。
     *
     * @param node         JSON 节点
     * @param field        字段名
     * @param defaultValue 缺省值
     * @return 非空字段值或缺省值
     */
    private static String text(JsonNode node, String field, String defaultValue) {
        if (node.has(field) && !node.get(field).isNull()) {
            String value = node.get(field).asText();
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return defaultValue;
    }
}
