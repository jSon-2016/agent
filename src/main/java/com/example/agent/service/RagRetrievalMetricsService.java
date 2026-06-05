package com.example.agent.service;

import com.example.agent.config.AgentRagProperties;
import com.example.agent.dto.RagSlaReport;
import com.example.agent.dto.RagSourceStats;
import com.example.agent.dto.RagSlaCompliance;
import com.example.agent.rag.RagMetricsContext;
import com.example.agent.rag.RagRetrievalSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * 线上 RAG 检索命中/未命中统计与 SLA 汇总。
 * <p>
 * 优先写入 Redis；无 Redis 时回退进程内计数（单实例有效）。
 * </p>
 */
@Service
public class RagRetrievalMetricsService {

    private static final String KEY_PREFIX = "agent:rag:metrics:";

    private final AgentRagProperties ragProperties;
    private final StringRedisTemplate redisTemplate;
    private final Map<String, DayBucket> memoryStore = new ConcurrentHashMap<>();

    public RagRetrievalMetricsService(AgentRagProperties ragProperties,
                                      @Autowired(required = false) StringRedisTemplate redisTemplate) {
        this.ragProperties = ragProperties;
        this.redisTemplate = redisTemplate;
    }

    /**
     * 记录一次检索结果（EVAL 来源或 metrics 关闭时跳过）。
     */
    public void record(RagRetrievalMode mode, boolean hit, long durationMs) {
        if (!ragProperties.isMetricsEnabled() || RagMetricsContext.shouldSkip()) {
            return;
        }
        RagRetrievalSource source = RagMetricsContext.currentSource();
        if (source == RagRetrievalSource.EVAL) {
            return;
        }
        String day = LocalDate.now().toString();
        long latency = Math.max(durationMs, 0);
        if (redisTemplate != null) {
            recordRedis(day, source, hit, latency);
        } else {
            recordMemory(day, source, hit, latency);
        }
    }

    public RagSlaReport querySla(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("to 不能早于 from");
        }
        long hits = 0;
        long misses = 0;
        long latSum = 0;
        long latCount = 0;
        List<Long> allLatencies = new ArrayList<>();
        Map<RagRetrievalSource, long[]> bySource = new ConcurrentHashMap<>();

        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            DayAggregate agg = loadDay(d.toString());
            hits += agg.hits();
            misses += agg.misses();
            latSum += agg.latencySum();
            latCount += agg.latencyCount();
            allLatencies.addAll(agg.latencySamples());
            for (Map.Entry<RagRetrievalSource, SourceAggregate> e : agg.bySource().entrySet()) {
                long[] arr = bySource.computeIfAbsent(e.getKey(), k -> new long[2]);
                arr[0] += e.getValue().hits();
                arr[1] += e.getValue().misses();
            }
        }

        RagSlaReport report = new RagSlaReport();
        report.setFromDate(from.toString());
        report.setToDate(to.toString());
        report.setTotalQueries(hits + misses);
        report.setHits(hits);
        report.setMisses(misses);
        report.setHitRatePercent(percent(hits, hits + misses));
        report.setMissRatePercent(percent(misses, hits + misses));
        report.setAvgLatencyMs(latCount == 0 ? 0 : latSum / latCount);
        report.setP50LatencyMs(percentile(allLatencies, 50));
        report.setP95LatencyMs(percentile(allLatencies, 95));
        report.setMaxLatencyMs(allLatencies.stream().mapToLong(Long::longValue).max().orElse(0));

        report.setTargetMinHitRatePercent(ragProperties.getSlaMinHitRatePercent());
        report.setTargetMaxP95LatencyMs(ragProperties.getSlaMaxP95LatencyMs());

        boolean hitRateMet = report.getTotalQueries() == 0
                || report.getHitRatePercent() >= ragProperties.getSlaMinHitRatePercent();
        boolean p95Met = allLatencies.isEmpty()
                || report.getP95LatencyMs() <= ragProperties.getSlaMaxP95LatencyMs();
        RagSlaCompliance compliance = new RagSlaCompliance(hitRateMet, p95Met, hitRateMet && p95Met);
        report.setCompliance(compliance);

        List<RagSourceStats> sourceStats = new ArrayList<>();
        for (RagRetrievalSource source : RagRetrievalSource.values()) {
            if (source == RagRetrievalSource.EVAL) {
                continue;
            }
            long[] arr = bySource.get(source);
            if (arr == null) {
                continue;
            }
            long sh = arr[0];
            long sm = arr[1];
            if (sh + sm == 0) {
                continue;
            }
            sourceStats.add(new RagSourceStats(source.name().toLowerCase(), sh, sm, percent(sh, sh + sm)));
        }
        report.setBySource(sourceStats);
        return report;
    }

    private void recordRedis(String day, RagRetrievalSource source, boolean hit, long latencyMs) {
        String baseKey = KEY_PREFIX + day;
        String sourceKey = baseKey + ":src:" + source.name().toLowerCase();
        redisTemplate.opsForHash().increment(baseKey, hit ? "hits" : "misses", 1);
        redisTemplate.opsForHash().increment(baseKey, "lat_sum", latencyMs);
        redisTemplate.opsForHash().increment(baseKey, "lat_count", 1);
        redisTemplate.opsForHash().increment(sourceKey, hit ? "hits" : "misses", 1);

        String latKey = baseKey + ":lat";
        redisTemplate.opsForList().leftPush(latKey, String.valueOf(latencyMs));
        redisTemplate.opsForList().trim(latKey, 0, Math.max(0, ragProperties.getMetricsLatencySampleSize() - 1));

        Duration ttl = Duration.ofDays(Math.max(1, ragProperties.getMetricsRetentionDays()));
        redisTemplate.expire(baseKey, ttl);
        redisTemplate.expire(sourceKey, ttl);
        redisTemplate.expire(latKey, ttl);
    }

    private void recordMemory(String day, RagRetrievalSource source, boolean hit, long latencyMs) {
        DayBucket bucket = memoryStore.computeIfAbsent(day, d -> new DayBucket());
        bucket.record(source, hit, latencyMs, ragProperties.getMetricsLatencySampleSize());
    }

    private DayAggregate loadDay(String day) {
        if (redisTemplate != null) {
            return loadDayFromRedis(day);
        }
        DayBucket bucket = memoryStore.get(day);
        return bucket != null ? bucket.toAggregate() : DayAggregate.empty();
    }

    private DayAggregate loadDayFromRedis(String day) {
        String baseKey = KEY_PREFIX + day;
        Map<Object, Object> hash = redisTemplate.opsForHash().entries(baseKey);
        long hits = parseLong(hash.get("hits"));
        long misses = parseLong(hash.get("misses"));
        long latSum = parseLong(hash.get("lat_sum"));
        long latCount = parseLong(hash.get("lat_count"));

        List<Long> latencies = new ArrayList<>();
        List<String> raw = redisTemplate.opsForList().range(baseKey + ":lat", 0, -1);
        if (raw != null) {
            for (String s : raw) {
                if (StringUtils.hasText(s)) {
                    latencies.add(Long.parseLong(s.trim()));
                }
            }
        }

        Map<RagRetrievalSource, SourceAggregate> bySource = new ConcurrentHashMap<>();
        for (RagRetrievalSource source : RagRetrievalSource.values()) {
            if (source == RagRetrievalSource.EVAL) {
                continue;
            }
            String sourceKey = baseKey + ":src:" + source.name().toLowerCase();
            Map<Object, Object> srcHash = redisTemplate.opsForHash().entries(sourceKey);
            if (srcHash.isEmpty()) {
                continue;
            }
            long sh = parseLong(srcHash.get("hits"));
            long sm = parseLong(srcHash.get("misses"));
            if (sh + sm > 0) {
                bySource.put(source, new SourceAggregate(sh, sm));
            }
        }
        return new DayAggregate(hits, misses, latSum, latCount, latencies, bySource);
    }

    private static long parseLong(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    static double percent(long part, long total) {
        if (total <= 0) {
            return 0.0;
        }
        return Math.round(part * 10000.0 / total) / 100.0;
    }

    static long percentile(List<Long> values, int p) {
        if (values == null || values.isEmpty()) {
            return 0L;
        }
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int index = (int) Math.ceil(p / 100.0 * sorted.size()) - 1;
        index = Math.max(0, Math.min(index, sorted.size() - 1));
        return sorted.get(index);
    }

    private record SourceAggregate(long hits, long misses) {
    }

    private record DayAggregate(long hits,
                                long misses,
                                long latencySum,
                                long latencyCount,
                                List<Long> latencySamples,
                                Map<RagRetrievalSource, SourceAggregate> bySource) {
        static DayAggregate empty() {
            return new DayAggregate(0, 0, 0, 0, List.of(), Map.of());
        }
    }

    private static final class DayBucket {
        private long hits;
        private long misses;
        private long latencySum;
        private long latencyCount;
        private final List<Long> latencies = new ArrayList<>();
        private final Map<RagRetrievalSource, long[]> bySource = new ConcurrentHashMap<>();

        synchronized void record(RagRetrievalSource source, boolean hit, long latencyMs, int sampleCap) {
            if (hit) {
                hits++;
            } else {
                misses++;
            }
            latencySum += latencyMs;
            latencyCount++;
            latencies.add(0, latencyMs);
            if (latencies.size() > sampleCap) {
                latencies.remove(latencies.size() - 1);
            }
            long[] arr = bySource.computeIfAbsent(source, s -> new long[2]);
            if (hit) {
                arr[0]++;
            } else {
                arr[1]++;
            }
        }

        synchronized DayAggregate toAggregate() {
            Map<RagRetrievalSource, SourceAggregate> map = new ConcurrentHashMap<>();
            for (Map.Entry<RagRetrievalSource, long[]> e : bySource.entrySet()) {
                map.put(e.getKey(), new SourceAggregate(e.getValue()[0], e.getValue()[1]));
            }
            return new DayAggregate(hits, misses, latencySum, latencyCount, new ArrayList<>(latencies), map);
        }
    }
}
