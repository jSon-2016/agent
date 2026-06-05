package com.example.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Agent 对话相关配置属性。
 * <p>
 * 绑定 {@code agent.chat} 前缀，控制知识库快速路径、关键词优先检索及工具路由等行为。
 * </p>
 */
@ConfigurationProperties(prefix = "agent.chat")
public class AgentChatProperties {

    /**
     * 知识库命中时直接返回（不调用大模型），通常 &lt; 100ms，满足 FAQ 类 2 秒 SLA。
     */
    private boolean fastKnowledgeEnabled = true;

    /**
     * 快速路径仅用关键词匹配，跳过 DashVector 向量检索（避免 Embedding 往返）。
     */
    private boolean keywordFirst = true;

    /**
     * 需要查单、建工单等工具的场景才走大模型；其余未命中知识库时单次 LLM。
     */
    private boolean toolRoutingEnabled = true;

    /**
     * 严格准确模式：政策/FAQ 仅输出知识库原文，未命中时固定话术，禁止 LLM 编造。
     * 查单、工单等仍走工具 + LLM。
     */
    private boolean strictKnowledgeAccuracy = true;

    public boolean isStrictKnowledgeAccuracy() {
        return strictKnowledgeAccuracy;
    }

    public void setStrictKnowledgeAccuracy(boolean strictKnowledgeAccuracy) {
        this.strictKnowledgeAccuracy = strictKnowledgeAccuracy;
    }

    /**
     * 是否启用知识库快速返回路径。
     *
     * @return 启用时返回 {@code true}
     */
    public boolean isFastKnowledgeEnabled() {
        return fastKnowledgeEnabled;
    }

    /**
     * 设置是否启用知识库快速返回路径。
     *
     * @param fastKnowledgeEnabled 是否启用
     */
    public void setFastKnowledgeEnabled(boolean fastKnowledgeEnabled) {
        this.fastKnowledgeEnabled = fastKnowledgeEnabled;
    }

    /**
     * 是否优先使用关键词匹配而非向量检索。
     *
     * @return 优先关键词时返回 {@code true}
     */
    public boolean isKeywordFirst() {
        return keywordFirst;
    }

    /**
     * 设置是否优先使用关键词匹配。
     *
     * @param keywordFirst 是否关键词优先
     */
    public void setKeywordFirst(boolean keywordFirst) {
        this.keywordFirst = keywordFirst;
    }

    /**
     * 是否启用工具路由（查单、建工单等场景走大模型工具调用）。
     *
     * @return 启用时返回 {@code true}
     */
    public boolean isToolRoutingEnabled() {
        return toolRoutingEnabled;
    }

    /**
     * 设置是否启用工具路由。
     *
     * @param toolRoutingEnabled 是否启用工具路由
     */
    public void setToolRoutingEnabled(boolean toolRoutingEnabled) {
        this.toolRoutingEnabled = toolRoutingEnabled;
    }
}
