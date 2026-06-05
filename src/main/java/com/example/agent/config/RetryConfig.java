package com.example.agent.config;

import org.springframework.context.annotation.Configuration;

/**
 * 重试机制配置占位类。
 * <p>
 * Resilience4j 的重试、熔断等策略已在 {@code application.yml} 中配置，
 * 此类作为 Spring 配置扫描入口保留，便于后续扩展编程式重试 Bean。
 * </p>
 */
@Configuration
public class RetryConfig {
    // Resilience4j 配置已在 application.yml 中，此处可留空
}
