package com.example.agent.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 启用异步 trace 落库。
 */
@Configuration
@EnableAsync
public class AsyncTraceConfig {
}
