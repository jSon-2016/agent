package com.example.agent.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 知识库命中条目 DTO。
 * <p>
 * 表示单条知识库匹配结果，包含触发关键词与对应知识原文。
 * </p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeHit {

    /** 知识库关键词（含别名，逗号分隔） */
    private String keywords;

    /** 知识库原文内容 */
    private String content;
}
