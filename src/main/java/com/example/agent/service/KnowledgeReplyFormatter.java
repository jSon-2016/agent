package com.example.agent.service;

import com.example.agent.dto.KnowledgeHit;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 知识库命中结果的回复格式化器。
 * <p>
 * 将 RAG 检索到的 KnowledgeHit 列表组装为用户友好的客服话术，
 * 单条与多条命中采用不同模板。
 * </p>
 */
@Component
public class KnowledgeReplyFormatter {

    /**
     * 将知识库命中列表格式化为完整回复文本。
     *
     * @param hits 知识库命中列表，可为 null 或空
     * @return 格式化后的客服回复
     */
    public String format(List<KnowledgeHit> hits) {
        if (hits == null || hits.isEmpty()) {
            return "暂无相关知识，如需进一步帮助请联系人工客服。";
        }
        // 单条命中：简洁问候 + 原文
        if (hits.size() == 1) {
            return "您好！" + hits.get(0).getContent();
        }
        // 多条命中：编号列表
        StringBuilder sb = new StringBuilder("您好！根据我司相关规定，为您说明如下：\n");
        for (int i = 0; i < hits.size(); i++) {
            sb.append(i + 1).append(". ").append(hits.get(i).getContent());
            if (i < hits.size() - 1) {
                sb.append("\n");
            }
        }
        return sb.toString();
    }
}
