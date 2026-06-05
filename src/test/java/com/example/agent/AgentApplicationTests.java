package com.example.agent;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * 全量上下文冒烟（需本地 MySQL/Redis/RabbitMQ）。日常 CI 请跑单元测试与 integration 包。
 */
@SpringBootTest
@ActiveProfiles("integration-test")
@Disabled("本地无完整中间件时使用 integration 包 Testcontainers 测试")
class AgentApplicationTests {

    @Test
    void contextLoads() {
    }
}
