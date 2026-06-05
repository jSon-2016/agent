package com.example.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Agent 规划-执行-反思闭环配置属性。
 * <p>
 * 绑定 {@code agent.loop} 前缀，控制思考模式下的迭代次数与是否启用闭环。
 * </p>
 */
@ConfigurationProperties(prefix = "agent.loop")
public class AgentLoopProperties {

    /** 是否启用 规划-执行-反思 闭环 */
    private boolean enabled = true;

    /** 反思未通过时的最大重试轮次（每轮含一次工具调用 + 一次反思） */
    private int maxIterations = 3;

    /**
     * 是否启用规划-执行-反思闭环。
     *
     * @return 启用时返回 {@code true}
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 设置是否启用闭环。
     *
     * @param enabled 是否启用
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * 获取最大迭代轮次。
     *
     * @return 最大轮次数
     */
    public int getMaxIterations() {
        return maxIterations;
    }

    /**
     * 设置最大迭代轮次。
     *
     * @param maxIterations 最大轮次数
     */
    public void setMaxIterations(int maxIterations) {
        this.maxIterations = maxIterations;
    }
}
