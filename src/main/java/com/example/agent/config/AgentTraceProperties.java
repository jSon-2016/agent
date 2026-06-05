package com.example.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Agent 链路追踪配置（agent.trace）。
 */
@ConfigurationProperties(prefix = "agent.trace")
public class AgentTraceProperties {

    /** 总开关 */
    private boolean enabled = true;

    /** 结构化日志（每轮 plan / tool / reflect） */
    private boolean logEnabled = true;

    /** 写入 MySQL t_agent_trace */
    private boolean dbEnabled = false;

    /** 上报 Langfuse Public API */
    private boolean langfuseEnabled = false;

    private String langfuseHost = "https://cloud.langfuse.com";

    private String langfusePublicKey = "";

    private String langfuseSecretKey = "";

    /** 单字段最大保留长度（日志/DB） */
    private int maxPayloadLength = 2000;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isLogEnabled() {
        return logEnabled;
    }

    public void setLogEnabled(boolean logEnabled) {
        this.logEnabled = logEnabled;
    }

    public boolean isDbEnabled() {
        return dbEnabled;
    }

    public void setDbEnabled(boolean dbEnabled) {
        this.dbEnabled = dbEnabled;
    }

    public boolean isLangfuseEnabled() {
        return langfuseEnabled;
    }

    public void setLangfuseEnabled(boolean langfuseEnabled) {
        this.langfuseEnabled = langfuseEnabled;
    }

    public String getLangfuseHost() {
        return langfuseHost;
    }

    public void setLangfuseHost(String langfuseHost) {
        this.langfuseHost = langfuseHost;
    }

    public String getLangfusePublicKey() {
        return langfusePublicKey;
    }

    public void setLangfusePublicKey(String langfusePublicKey) {
        this.langfusePublicKey = langfusePublicKey;
    }

    public String getLangfuseSecretKey() {
        return langfuseSecretKey;
    }

    public void setLangfuseSecretKey(String langfuseSecretKey) {
        this.langfuseSecretKey = langfuseSecretKey;
    }

    public int getMaxPayloadLength() {
        return maxPayloadLength;
    }

    public void setMaxPayloadLength(int maxPayloadLength) {
        this.maxPayloadLength = maxPayloadLength;
    }
}
