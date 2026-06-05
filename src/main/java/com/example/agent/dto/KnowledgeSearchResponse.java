package com.example.agent.dto;

import lombok.Data;

import java.util.List;

/**
 * 知识库检索响应 DTO。
 * <p>
 * 封装知识库搜索的结果，包括命中条目列表与拼接后的内容文本。
 * </p>
 */
@Data
public class KnowledgeSearchResponse {

    /** HTTP 风格状态码，成功时为 200 */
    private int code;

    /** 用户提交的检索问题 */
    private String question;

    /** 命中的知识条目列表 */
    private List<KnowledgeHit> hits;

    /** 命中内容拼接字符串（未命中时为空字符串） */
    private String content;

    /**
     * 工厂方法：构建知识库检索响应。
     *
     * @param question 检索问题
     * @param hits     命中条目列表
     * @param content  拼接后的内容，可为 null
     * @return 填充完成的 KnowledgeSearchResponse
     */
    public static KnowledgeSearchResponse of(String question, List<KnowledgeHit> hits, String content) {
        KnowledgeSearchResponse r = new KnowledgeSearchResponse();
        r.code = 200;
        r.question = question;
        r.hits = hits;
        // null 安全处理，避免前端收到 null
        r.content = content != null ? content : "";
        return r;
    }
}
