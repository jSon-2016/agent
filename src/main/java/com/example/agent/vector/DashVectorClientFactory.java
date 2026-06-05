package com.example.agent.vector;



import com.aliyun.dashvector.DashVectorClient;

import com.aliyun.dashvector.DashVectorClientConfig;

import com.example.agent.config.DashVectorProperties;

import jakarta.annotation.PreDestroy;

import org.slf4j.Logger;

import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Component;

import org.springframework.util.StringUtils;



import java.util.List;

import java.util.Optional;



/**

 * DashVector 客户端工厂。

 * <p>

 * 根据配置或环境变量（DASHVECTOR_API_KEY、DASHVECTOR_ENDPOINT）创建单例客户端；

 * 未启用或未配置时 client 为 null，向量检索将回退关键词匹配。

 * </p>

 */

@Component

public class DashVectorClientFactory implements AutoCloseable {



    private static final Logger log = LoggerFactory.getLogger(DashVectorClientFactory.class);



    private final DashVectorProperties properties;

    private final DashVectorClient client;

    /** client 为 null 时的原因，便于排查 */

    private final String unavailableReason;



    public DashVectorClientFactory(DashVectorProperties properties) {

        this.properties = properties;

        ClientInitResult result = createClient(properties);

        this.client = result.client();

        this.unavailableReason = result.reason();

    }



    public Optional<DashVectorClient> getClient() {

        return Optional.ofNullable(client);

    }



    /**

     * 向量客户端是否可用（以 client 非空为准）。

     */

    public boolean isAvailable() {

        return client != null;

    }



    /** 不可用时的人类可读原因 */

    public String getUnavailableReason() {

        return unavailableReason;

    }



    @Override

    @PreDestroy

    public void close() {

        if (client != null) {

            try {

                client.close();

            } catch (Exception e) {

                log.debug("关闭 DashVector 客户端: {}", e.getMessage());

            }

        }

    }



    private record ClientInitResult(DashVectorClient client, String reason) {

    }



    private static ClientInitResult createClient(DashVectorProperties properties) {

        if (!properties.isEnabled()) {

            return new ClientInitResult(null, "agent.dashvector.enabled=false");

        }



        String apiKey = resolveApiKey(properties);

        String endpointRaw = resolveEndpoint(properties);

        if (!StringUtils.hasText(apiKey) || !StringUtils.hasText(endpointRaw)) {

            log.warn("DashVector 未配置 api-key/endpoint，向量检索将回退为关键词匹配");

            return new ClientInitResult(null, "未配置 DASHVECTOR_API_KEY / DASHVECTOR_ENDPOINT");

        }



        apiKey = DashVectorEndpointNormalizer.sanitizeCredential(apiKey);

        List<String> endpointCandidates = DashVectorEndpointNormalizer.endpointCandidates(endpointRaw);

        if (endpointCandidates.isEmpty()) {

            log.warn("DashVector endpoint 无效: {}", maskEndpoint(endpointRaw));

            return new ClientInitResult(null, "Endpoint 为空或格式无效");

        }



        Exception lastError = null;

        for (String endpoint : endpointCandidates) {

            try {

                DashVectorClientConfig config = DashVectorClientConfig.builder()

                        .apiKey(apiKey)

                        .endpoint(endpoint)

                        .timeout(30f)

                        .build();

                DashVectorClient dashVectorClient = new DashVectorClient(config);

                log.info("DashVector 客户端已初始化, endpoint={}, collection={}",

                        maskEndpoint(endpoint), properties.getCollectionName());

                return new ClientInitResult(dashVectorClient, null);

            } catch (Exception e) {

                lastError = e;

                log.debug("DashVector 尝试 endpoint={} 失败: {}", maskEndpoint(endpoint), e.getMessage());

            }

        }



        String reason = lastError != null ? lastError.getMessage() : "未知错误";

        log.warn(

                "DashVector 客户端初始化失败（{}），原始 endpoint={}，已尝试 {}，向量检索将回退为关键词匹配",

                reason,

                maskEndpoint(endpointRaw),

                endpointCandidates);

        return new ClientInitResult(null, reason);

    }



    private static String resolveApiKey(DashVectorProperties properties) {

        if (StringUtils.hasText(properties.getApiKey())) {

            return properties.getApiKey();

        }

        return System.getenv("DASHVECTOR_API_KEY");

    }



    private static String resolveEndpoint(DashVectorProperties properties) {

        if (StringUtils.hasText(properties.getEndpoint())) {

            return properties.getEndpoint();

        }

        return System.getenv("DASHVECTOR_ENDPOINT");

    }



    private static String maskEndpoint(String endpoint) {

        if (!StringUtils.hasText(endpoint)) {

            return "(empty)";

        }

        String v = endpoint.trim();

        if (v.length() <= 12) {

            return v;

        }

        return v.substring(0, 8) + "..." + v.substring(v.length() - 4);

    }

}


