package com.example.agent.vector;

import com.example.agent.config.DashVectorProperties;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DashVectorEndpointNormalizerTest {

    @Test
    void normalizeHost_stripsHttpsAndTrailingSlash() {
        assertEquals(
                "vrs-cn-abc.dashvector.cn-hangzhou.aliyuncs.com",
                DashVectorEndpointNormalizer.normalizeHost(
                        "https://vrs-cn-abc.dashvector.cn-hangzhou.aliyuncs.com/"));
    }

    @Test
    void normalizeHost_keepsBareHostname() {
        assertEquals(
                "vrs-cn-abc.dashvector.cn-hangzhou.aliyuncs.com",
                DashVectorEndpointNormalizer.normalizeHost("vrs-cn-abc.dashvector.cn-hangzhou.aliyuncs.com"));
    }

    @Test
    void sanitizeCredential_stripsQuotes() {
        assertEquals("dv-key", DashVectorEndpointNormalizer.sanitizeCredential("\"dv-key\""));
    }

    @Test
    void endpointCandidates_prefersHostThenHttps() {
        List<String> candidates = DashVectorEndpointNormalizer.endpointCandidates(
                "https://vrs-cn-abc.dashvector.cn-hangzhou.aliyuncs.com");
        assertEquals(2, candidates.size());
        assertEquals("vrs-cn-abc.dashvector.cn-hangzhou.aliyuncs.com", candidates.get(0));
        assertEquals("https://vrs-cn-abc.dashvector.cn-hangzhou.aliyuncs.com", candidates.get(1));
    }

    @Test
    void normalizeHost_blankReturnsNull() {
        assertNull(DashVectorEndpointNormalizer.normalizeHost("   "));
    }
}
