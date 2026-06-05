package com.example.agent.intent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.util.StringUtils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 解析小模型意图分类 JSON 输出。
 */
public final class IntentJsonParser {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Pattern JSON_BLOCK = Pattern.compile("```(?:json)?\\s*([\\s\\S]*?)```", Pattern.CASE_INSENSITIVE);

    private IntentJsonParser() {
    }

    public static ChatIntentType parse(String raw) {
        JsonNode node = parseNode(raw);
        if (node == null) {
            return null;
        }
        if (node.has("intent") && !node.get("intent").isNull()) {
            return ChatIntentType.fromLabel(node.get("intent").asText());
        }
        if (node.has("needsTools")) {
            return node.get("needsTools").asBoolean(false) ? ChatIntentType.TOOL : ChatIntentType.FAQ;
        }
        return null;
    }

    private static JsonNode parseNode(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        try {
            return MAPPER.readTree(extractJson(raw.trim()));
        } catch (Exception e) {
            return null;
        }
    }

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
}
