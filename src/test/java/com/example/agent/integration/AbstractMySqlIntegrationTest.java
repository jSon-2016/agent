package com.example.agent.integration;

import com.example.agent.entity.Order;
import com.example.agent.entity.User;
import com.example.agent.repository.OrderRepository;
import com.example.agent.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Testcontainers MySQL + MockMvc 集成测试基类。
 * <p>Docker 不可用或 Windows 路径异常时整类跳过（见 {@link DockerConditions}）。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@EnabledIf("com.example.agent.integration.DockerConditions#isDockerAvailable")
@ActiveProfiles("integration-test")
@Import(IntegrationTestConfig.class)
public abstract class AbstractMySqlIntegrationTest {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("agent_test")
            .withUsername("test")
            .withPassword("test");

    @MockBean
    protected StringRedisTemplate stringRedisTemplate;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected OrderRepository orderRepository;

    @Autowired
    protected PasswordEncoder passwordEncoder;

    @DynamicPropertySource
    static void datasourceProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    @BeforeEach
    void seedBaseData() {
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> ops = org.mockito.Mockito.mock(ValueOperations.class);
        when(stringRedisTemplate.opsForValue()).thenReturn(ops);
        when(ops.get(anyString())).thenReturn(null);

        if (userRepository.findByUserId("vip01").isEmpty()) {
            User vip = new User();
            vip.setUserId("vip01");
            vip.setRole("VIP");
            vip.setPassword(passwordEncoder.encode("123456"));
            userRepository.save(vip);
        }
        if (userRepository.findByUserId("user1").isEmpty()) {
            User user = new User();
            user.setUserId("user1");
            user.setRole("USER");
            user.setPassword(passwordEncoder.encode("123456"));
            userRepository.save(user);
        }
        if (orderRepository.findByOrderId("ORD-2024-001").isEmpty()) {
            Order order = new Order();
            order.setOrderId("ORD-2024-001");
            order.setUserId("user1");
            order.setAmount(new BigDecimal("299.99"));
            order.setStatus("PAID");
            order.setLogistics("SF1234567890");
            order.setCreatedAt(LocalDateTime.now());
            orderRepository.save(order);
        }
    }
}
