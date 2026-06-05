package com.example.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Agent 大模型调用参数（准确性优先）。
 * <p>
 * {@code temperature=0} 降低采样随机性；生产可在 DashScope 微调后将 {@link #model} 设为微调模型 ID。
 * </p>
 */
@ConfigurationProperties(prefix = "agent.llm")
public class AgentLlmProperties {

    /**
     * 覆盖 Spring AI 默认模型；微调完成后填 DashScope 上的 model 名，如 {@code qwen-turbo-ft-xxx}。
     */
    private String model;

    /** 主对话 / 工具调用温度，默认 0 以提高稳定性 */
    private double temperature = 0.0;

    /** 核采样 top_p，略低于 1 可进一步收敛输出 */
    private Double topP = 0.85;

    /** 规划阶段温度（JSON 结构化输出），默认与 {@link #temperature} 相同 */
    private Double planTemperature;

    /** 执行阶段温度（含工具调用） */
    private Double executeTemperature;

    /** 反思阶段温度（JSON 评估） */
    private Double reflectTemperature;

    /** 意图分类温度，固定 0 以保证路由稳定 */
    private double intentTemperature = 0.0;

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public double getTemperature() {
        return temperature;
    }

    public void setTemperature(double temperature) {
        this.temperature = temperature;
    }

    public Double getTopP() {
        return topP;
    }

    public void setTopP(Double topP) {
        this.topP = topP;
    }

    public Double getPlanTemperature() {
        return planTemperature;
    }

    public void setPlanTemperature(Double planTemperature) {
        this.planTemperature = planTemperature;
    }

    public Double getExecuteTemperature() {
        return executeTemperature;
    }

    public void setExecuteTemperature(Double executeTemperature) {
        this.executeTemperature = executeTemperature;
    }

    public Double getReflectTemperature() {
        return reflectTemperature;
    }

    public void setReflectTemperature(Double reflectTemperature) {
        this.reflectTemperature = reflectTemperature;
    }

    public double getIntentTemperature() {
        return intentTemperature;
    }

    public void setIntentTemperature(double intentTemperature) {
        this.intentTemperature = intentTemperature;
    }

    public double resolvePlanTemperature() {
        return planTemperature != null ? planTemperature : temperature;
    }

    public double resolveExecuteTemperature() {
        return executeTemperature != null ? executeTemperature : temperature;
    }

    public double resolveReflectTemperature() {
        return reflectTemperature != null ? reflectTemperature : temperature;
    }
}
