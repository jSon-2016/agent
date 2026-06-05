package com.example.agent.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 线上 RAG 命中/未命中与 SLA 汇总（Admin 查询）。
 */
@Data
public class RagSlaReport {

    private String fromDate;
    private String toDate;
    private long totalQueries;
    private long hits;
    private long misses;
    private double hitRatePercent;
    private double missRatePercent;
    private long avgLatencyMs;
    private long p50LatencyMs;
    private long p95LatencyMs;
    private long maxLatencyMs;

    /** SLA 目标（来自配置） */
    private double targetMinHitRatePercent;
    private long targetMaxP95LatencyMs;

    private RagSlaCompliance compliance = new RagSlaCompliance();
    private List<RagSourceStats> bySource = new ArrayList<>();
}
