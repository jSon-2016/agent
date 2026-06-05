package com.example.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 本地知识库文件配置属性。
 * <p>
 * 绑定 {@code agent.knowledge} 前缀，指定知识库文件路径及检索时是否热重载。
 * </p>
 */
@ConfigurationProperties(prefix = "agent.knowledge")
public class KnowledgeBaseProperties {

    /** file:./knowledge/knowledge.txt 或 file:./knowledge/knowledge.xlsx */
    private String path = "file:./knowledge/knowledge.txt";

    /** 为 true 时每次检索前重新加载文件（便于开发调试） */
    private boolean reloadOnSearch = false;

    /**
     * 获取知识库文件路径（Spring Resource 格式）。
     *
     * @return 文件路径，如 {@code file:./knowledge/knowledge.txt}
     */
    public String getPath() {
        return path;
    }

    /**
     * 设置知识库文件路径。
     *
     * @param path Spring Resource 格式路径
     */
    public void setPath(String path) {
        this.path = path;
    }

    /**
     * 是否在每次检索前重新加载知识库文件。
     *
     * @return 热重载时返回 {@code true}
     */
    public boolean isReloadOnSearch() {
        return reloadOnSearch;
    }

    /**
     * 设置是否在检索前热重载。
     *
     * @param reloadOnSearch 是否热重载
     */
    public void setReloadOnSearch(boolean reloadOnSearch) {
        this.reloadOnSearch = reloadOnSearch;
    }
}
