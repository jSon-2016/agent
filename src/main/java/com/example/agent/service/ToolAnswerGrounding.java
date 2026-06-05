package com.example.agent.service;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 查单/工单类回复校验：以工具返回与订单号为准，不用知识库 FAQ 评估。
 */
@Component
public class ToolAnswerGrounding {

    private static final Pattern ORDER_ID_PATTERN = Pattern.compile("(?i)(ORD-\\d+(?:-\\d+)*)");
    private static final Pattern GENERIC_LOGISTICS_FAQ = Pattern.compile(
            "请提供订单号.*订单详情.*物流|可在订单详情查看物流轨迹");

    /**
     * 答复是否像真实工具查单结果（而非通用 FAQ）。
     */
    public boolean looksLikeToolAnswer(String answer) {
        if (!StringUtils.hasText(answer)) {
            return false;
        }
        if (ORDER_ID_PATTERN.matcher(answer).find()) {
            return true;
        }
        return answer.contains("订单号：")
                || answer.contains("订单号:")
                || (answer.contains("状态") && answer.contains("金额"))
                || answer.contains("物流：")
                || answer.contains("物流单号")
                || answer.contains("工单")
                || answer.contains("已提交");
    }

    /**
     * 是否像「请提供订单号查物流」类通用 FAQ（查单场景下视为错误答复）。
     */
    public boolean looksLikeGenericLogisticsFaq(String answer) {
        if (!StringUtils.hasText(answer)) {
            return false;
        }
        return GENERIC_LOGISTICS_FAQ.matcher(answer.replaceAll("\\s+", "")).find()
                || (answer.contains("请提供订单号") && !ORDER_ID_PATTERN.matcher(answer).find());
    }

    /**
     * 工具类任务：答复须与问题中的订单号或工作记忆中的工具结果一致。
     */
    public boolean isConsistentWithToolTask(String userMessage, String answer, String workingMemory) {
        if (!StringUtils.hasText(answer)) {
            return false;
        }
        if (looksLikeGenericLogisticsFaq(answer)) {
            return false;
        }
        String memory = workingMemory != null ? workingMemory : "";
        if (memory.contains("queryOrder") || memory.contains("createWorkOrder")) {
            if (looksLikeToolAnswer(answer)) {
                return orderIdConsistent(userMessage, answer, memory);
            }
        }
        return looksLikeToolAnswer(answer) && orderIdConsistent(userMessage, answer, memory);
    }

    public String extractOrderId(String text) {
        if (!StringUtils.hasText(text)) {
            return null;
        }
        Matcher m = ORDER_ID_PATTERN.matcher(text);
        return m.find() ? m.group(1) : null;
    }

    private boolean orderIdConsistent(String userMessage, String answer, String workingMemory) {
        String expected = extractOrderId(userMessage);
        if (expected == null) {
            return true;
        }
        String upper = expected.toUpperCase();
        return answer.toUpperCase().contains(upper) || workingMemory.toUpperCase().contains(upper);
    }
}
