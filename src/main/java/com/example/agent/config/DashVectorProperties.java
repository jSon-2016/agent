package com.example.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 阿里云 DashVector 向量数据库配置属性。
 * <p>
 * 绑定 {@code agent.dashvector} 前缀，用于知识库向量检索的连接参数与检索策略。
 * </p>
 */
@ConfigurationProperties(prefix = "agent.dashvector")
public class DashVectorProperties {

    /** 是否启用 DashVector（需配置 api-key 与 endpoint） */
    private boolean enabled = true;

    /** DashVector API 密钥 */
    private String apiKey;

    /** DashVector 服务端点 URL */
    private String endpoint;

    /** Collection 名称，不存在时自动创建 */
    private String collectionName = "agent-knowledge";

    /** 与 Embedding 模型维度一致，text-embedding-v3 默认 1024 */
    private int dimension = 1024;

    /** 向量检索返回条数 */
    private int topK = 3;

    /** 最低余弦相似度（1 - DashVector 余弦距离），0~1，越大越严格 */
    private double similarityThreshold = 0.4;

    /**
     * 是否启用 DashVector 向量检索。
     *
     * @return 启用时返回 {@code true}
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 设置是否启用 DashVector。
     *
     * @param enabled 是否启用
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * 获取 API 密钥。
     *
     * @return API 密钥字符串
     */
    public String getApiKey() {
        return apiKey;
    }

    /**
     * 设置 API 密钥。
     *
     * @param apiKey API 密钥
     */
    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    /**
     * 获取服务端点 URL。
     *
     * @return 端点地址
     */
    public String getEndpoint() {
        return endpoint;
    }

    /**
     * 设置服务端点 URL。
     *
     * @param endpoint 端点地址
     */
    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    /**
     * 获取向量集合（Collection）名称。
     *
     * @return 集合名称
     */
    public String getCollectionName() {
        return collectionName;
    }

    /**
     * 设置向量集合名称。
     *
     * @param collectionName 集合名称
     */
    public void setCollectionName(String collectionName) {
        this.collectionName = collectionName;
    }

    /**
     * 获取向量维度。
     *
     * @return 维度数值
     */
    public int getDimension() {
        return dimension;
    }

    /**
     * 设置向量维度。
     *
     * @param dimension 维度数值
     */
    public void setDimension(int dimension) {
        this.dimension = dimension;
    }

    /**
     * 获取检索返回的最大条数。
     *
     * @return topK 值
     */
    public int getTopK() {
        return topK;
    }

    /**
     * 设置检索返回的最大条数。
     *
     * @param topK topK 值
     */
    public void setTopK(int topK) {
        this.topK = topK;
    }

    /**
     * 获取相似度阈值。
     *
     * @return 阈值（0~1）
     */
    public double getSimilarityThreshold() {
        return similarityThreshold;
    }

    /**
     * 设置相似度阈值。
     *
     * @param similarityThreshold 阈值（0~1）
     */
    public void setSimilarityThreshold(double similarityThreshold) {
        this.similarityThreshold = similarityThreshold;
    }

    /**
     * 判断 DashVector 是否已完整配置（启用且密钥与端点非空）。
     *
     * @return 配置完整时返回 {@code true}
     */
    public boolean isConfigured() {
        return enabled && apiKey != null && !apiKey.isBlank()
                && endpoint != null && !endpoint.isBlank();
    }
}
