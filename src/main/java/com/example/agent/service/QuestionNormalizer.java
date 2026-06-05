package com.example.agent.service;

import org.springframework.util.StringUtils;

/**
 * 用户问题归一化工具。
 * <p>
 * 将标点、空白差异消除后生成统一字符串，
 * 使「退货政策？」与「退货 政策」等类似问法命中同一 Redis 缓存键。
 * </p>
 */
public final class QuestionNormalizer {

    /** 私有构造，禁止实例化 */
    private QuestionNormalizer() {
    }

    /**
     * 归一化用户问题：trim、小写、去除空白与标点。
     *
     * @param question 原始问题
     * @return 归一化后的字符串，空输入返回空串
     */
    public static String normalize(String question) {
        if (!StringUtils.hasText(question)) {
            return "";
        }
        return question.trim()
                .toLowerCase()
                .replaceAll("[\\s\\p{Punct}]+", "");
    }
}
