package com.example.agent.vector;

/**
 * DashVector 检索分数换算。
 * <p>
 * Collection 使用 {@code cosine} 度量时，query 返回的 {@code score} 为<strong>余弦距离</strong>
 * （0=完全相同，2=完全相反），越小越相似——不是 0~1 的相似度。
 * 配置项 {@code similarity-threshold} 按「余弦相似度 = 1 - 距离」理解。
 * </p>
 */
public final class DashVectorScoring {

    private DashVectorScoring() {
    }

    /** 余弦距离 → 余弦相似度（约 [-1, 1]，FAQ 场景常见 0.3~0.9） */
    public static double toCosineSimilarity(float cosineDistance) {
        return 1.0 - cosineDistance;
    }

    /** 是否达到配置的最低相似度 */
    public static boolean meetsThreshold(float cosineDistance, double minSimilarity) {
        return toCosineSimilarity(cosineDistance) >= minSimilarity;
    }
}
