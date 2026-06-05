package com.example.agent.intent;

import org.springframework.util.StringUtils;

import java.util.regex.Pattern;

/**
 * 正则意图回退：LLM 不可用或解析失败时使用。
 */
public final class RegexChatIntentFallback {

    private static final Pattern ORDER_PATTERN = Pattern.compile(
            "(?i)(ORD-\\d+|订单号|查订单|查单|我的订单|物流单号|订单状态|订单详情|到哪了|发货了吗)");
    private static final Pattern WORK_ORDER_PATTERN = Pattern.compile(
            "(退款申请|申请退款|创建工单|提交工单|投诉|报修|工单|我要退|帮我退)");

    private RegexChatIntentFallback() {
    }

    public static ChatIntentType classify(String message) {
        if (!StringUtils.hasText(message)) {
            return ChatIntentType.FAQ;
        }
        if (ORDER_PATTERN.matcher(message).find() || WORK_ORDER_PATTERN.matcher(message).find()) {
            return ChatIntentType.TOOL;
        }
        return ChatIntentType.FAQ;
    }
}
