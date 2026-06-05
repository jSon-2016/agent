package com.example.agent.service;

/**
 * 知识库条目记录。
 * <p>
 * 表示一条 FAQ 或政策知识：{@code keyword} 为检索关键词（可含逗号分隔别名），
 * {@code content} 为返回给用户的正文内容。
 * </p>
 *
 * @param keyword 关键词或别名集合（逗号分隔）
 * @param content 知识正文
 */
public record KnowledgeEntry(String keyword, String content) {
}
