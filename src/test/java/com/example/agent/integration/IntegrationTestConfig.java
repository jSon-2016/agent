package com.example.agent.integration;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;

import static org.mockito.Mockito.mock;

@TestConfiguration
@Profile("integration-test")
public class IntegrationTestConfig {

    @Bean
    @Primary
    RabbitTemplate rabbitTemplate() {
        return mock(RabbitTemplate.class);
    }
}
