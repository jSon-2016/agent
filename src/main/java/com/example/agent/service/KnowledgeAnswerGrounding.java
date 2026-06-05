package com.example.agent.service;

import com.example.agent.dto.KnowledgeHit;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 知识库回复 grounding 校验器。
 * <p>
 * 用于思考模式下校验模型回复是否基于知识库原文，避免编造政策流程或客服话术。
 * </p>
 */
@Component
public class KnowledgeAnswerGrounding {

    /** 判定为有效重叠的最小字符数 */
    private static final int MIN_OVERLAP_CHARS = 8;

    /**
     * 判断答复是否在知识库原文中有足够依据（子串或核心片段匹配）。
     *
     * @param answer 模型生成的答复
     * @param hits   知识库命中列表
     * @return 若答复与任一命中内容存在有效重叠则返回 true
     */
    public boolean isGroundedInKnowledge(String answer, List<KnowledgeHit> hits) {
        if (!StringUtils.hasText(answer) || hits == null || hits.isEmpty()) {
            return false;
        }
        String normalizedAnswer = normalize(answer);
        for (KnowledgeHit hit : hits) {
            if (!StringUtils.hasText(hit.getContent())) {
                continue;
            }
            String content = normalize(hit.getContent());
            // 完整内容包含关系
            if (normalizedAnswer.contains(content)) {
                return true;
            }
            // 较长内容取前 24 字符核心片段做模糊匹配
            if (content.length() >= MIN_OVERLAP_CHARS) {
                String core = content.substring(0, Math.min(24, content.length()));
                if (normalizedAnswer.contains(core)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 启发式检测答复是否像编造的政策类话术（常见幻觉短语）。
     *
     * @param answer 模型答复
     * @param hits   知识库命中列表
     * @return 若未 grounding 且含典型编造短语则返回 true
     */
    public boolean looksLikeHallucinatedPolicyAnswer(String answer, List<KnowledgeHit> hits) {
        if (!StringUtils.hasText(answer) || hits.isEmpty()) {
            return false;
        }
        if (isGroundedInKnowledge(answer, hits)) {
            return false;
        }
        String a = answer;
        return a.contains("联系客服")
                || a.contains("支付成功")
                || a.contains("随时告知")
                || a.contains("如需其他帮助");
    }

    /**
     * 归一化文本：去除空白与标点，便于子串比较。
     *
     * @param text 原始文本
     * @return 归一化后的文本
     */
    private static String normalize(String text) {
        return text.replaceAll("\\s+", "")
                .replaceAll("[，。！？、；：\"'\\s]", "");
    }
}
