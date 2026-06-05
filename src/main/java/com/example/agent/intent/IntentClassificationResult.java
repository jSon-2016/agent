package com.example.agent.intent;

/**
 * 单次意图分类结果（含来源与耗时，供 Trace / Admin 展示）。
 */
public record IntentClassificationResult(
        ChatIntentType intent,
        IntentClassificationSource source,
        boolean needsTools,
        long durationMs,
        String messagePreview
) {
    public static IntentClassificationResult blank() {
        return new IntentClassificationResult(
                ChatIntentType.FAQ, IntentClassificationSource.BLANK, false, 0, "");
    }
}
