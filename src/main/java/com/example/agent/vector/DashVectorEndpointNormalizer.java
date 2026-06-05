package com.example.agent.vector;

import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * DashVector Endpoint 规范化。
 * <p>
 * 控制台 Cluster Endpoint 一般为纯域名；部分文档/用户会粘贴带 {@code https://} 的 URL，
 * SDK 会报 {@code Invalid endpoint}。此处统一清洗并生成候选格式。
 * </p>
 */
public final class DashVectorEndpointNormalizer {

    private DashVectorEndpointNormalizer() {
    }

    /**
     * 去除首尾空白与引号。
     */
    public static String sanitizeCredential(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String v = value.trim();
        if ((v.startsWith("\"") && v.endsWith("\"")) || (v.startsWith("'") && v.endsWith("'"))) {
            v = v.substring(1, v.length() - 1).trim();
        }
        return StringUtils.hasText(v) ? v : null;
    }

    /**
     * 规范为 SDK 首选格式：纯域名，无协议、无路径、无末尾斜杠。
     */
    public static String normalizeHost(String raw) {
        String v = sanitizeCredential(raw);
        if (v == null) {
            return null;
        }
        while (v.endsWith("/")) {
            v = v.substring(0, v.length() - 1);
        }
        if (v.regionMatches(true, 0, "https://", 0, 8)) {
            v = v.substring(8);
        } else if (v.regionMatches(true, 0, "http://", 0, 7)) {
            v = v.substring(7);
        }
        int slash = v.indexOf('/');
        if (slash > 0) {
            v = v.substring(0, slash);
        }
        return StringUtils.hasText(v) ? v : null;
    }

    /**
     * 创建客户端时依次尝试：纯域名 → https://域名。
     */
    public static List<String> endpointCandidates(String raw) {
        String host = normalizeHost(raw);
        if (host == null) {
            return List.of();
        }
        List<String> candidates = new ArrayList<>(2);
        candidates.add(host);
        String withScheme = "https://" + host;
        if (!withScheme.equals(host)) {
            candidates.add(withScheme);
        }
        return candidates;
    }
}
