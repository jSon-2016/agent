package com.example.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 意图分类配置（agent.intent）：小模型 FAQ vs 查单/工单。
 */
@ConfigurationProperties(prefix = "agent.intent")
public class AgentIntentProperties {

    /** 使用小模型 LLM 分类（关闭则仅用正则） */
    private boolean llmEnabled = true;

    /** 分类模型，默认 qwen-turbo（低延迟） */
    private String model = "qwen-turbo";

    /** LLM 失败或未配置 API Key 时回退正则 */
    private boolean fallbackRegexEnabled = true;

    /** 缓存分类结果到 Redis（相同问法不重复调模型） */
    private boolean cacheEnabled = true;

    public boolean isLlmEnabled() {
        return llmEnabled;
    }

    public void setLlmEnabled(boolean llmEnabled) {
        this.llmEnabled = llmEnabled;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public boolean isFallbackRegexEnabled() {
        return fallbackRegexEnabled;
    }

    public void setFallbackRegexEnabled(boolean fallbackRegexEnabled) {
        this.fallbackRegexEnabled = fallbackRegexEnabled;
    }

    public boolean isCacheEnabled() {
        return cacheEnabled;
    }

    public void setCacheEnabled(boolean cacheEnabled) {
        this.cacheEnabled = cacheEnabled;
    }
}
