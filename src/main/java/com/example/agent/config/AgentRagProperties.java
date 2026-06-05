package com.example.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * RAG 检索策略配置（agent.rag）。
 */
@ConfigurationProperties(prefix = "agent.rag")
public class AgentRagProperties {

    /**
     * 是否默认使用 hybrid（关键词 ∪ 向量）。
     * false 时快车道与默认检索仅关键词。
     */
    private boolean hybridEnabled = true;

    /**
     * 严格准确模式下是否仅用关键词检索（更可复现、可评测；默认 true）。
     * false 时在严格模式下仍可使用 hybrid。
     */
    private boolean strictKeywordOnly = true;

    /** 是否记录线上 RAG 命中/未命中（Redis 或内存） */
    private boolean metricsEnabled = true;

    /** 指标保留天数（Redis key TTL） */
    private int metricsRetentionDays = 30;

    /** 每日 latency 采样上限（用于 P95） */
    private int metricsLatencySampleSize = 1000;

    /** SLA：最低命中率（%） */
    private double slaMinHitRatePercent = 85.0;

    /** SLA：P95 检索延迟上限（毫秒） */
    private long slaMaxP95LatencyMs = 500;

    public boolean isMetricsEnabled() {
        return metricsEnabled;
    }

    public void setMetricsEnabled(boolean metricsEnabled) {
        this.metricsEnabled = metricsEnabled;
    }

    public int getMetricsRetentionDays() {
        return metricsRetentionDays;
    }

    public void setMetricsRetentionDays(int metricsRetentionDays) {
        this.metricsRetentionDays = metricsRetentionDays;
    }

    public int getMetricsLatencySampleSize() {
        return metricsLatencySampleSize;
    }

    public void setMetricsLatencySampleSize(int metricsLatencySampleSize) {
        this.metricsLatencySampleSize = metricsLatencySampleSize;
    }

    public double getSlaMinHitRatePercent() {
        return slaMinHitRatePercent;
    }

    public void setSlaMinHitRatePercent(double slaMinHitRatePercent) {
        this.slaMinHitRatePercent = slaMinHitRatePercent;
    }

    public long getSlaMaxP95LatencyMs() {
        return slaMaxP95LatencyMs;
    }

    public void setSlaMaxP95LatencyMs(long slaMaxP95LatencyMs) {
        this.slaMaxP95LatencyMs = slaMaxP95LatencyMs;
    }

    public boolean isStrictKeywordOnly() {
        return strictKeywordOnly;
    }

    public void setStrictKeywordOnly(boolean strictKeywordOnly) {
        this.strictKeywordOnly = strictKeywordOnly;
    }

    public boolean isHybridEnabled() {
        return hybridEnabled;
    }

    public void setHybridEnabled(boolean hybridEnabled) {
        this.hybridEnabled = hybridEnabled;
    }
}
