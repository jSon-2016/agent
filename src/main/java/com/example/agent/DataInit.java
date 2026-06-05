package com.example.agent;

import com.example.agent.entity.Order;
import com.example.agent.entity.User;
import com.example.agent.repository.OrderRepository;
import com.example.agent.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 开发环境数据初始化：测试用户默认密码 {@code 123456}（BCrypt）。
 * <p>在 {@link UserPasswordColumnMigrator} 之后执行。</p>
 */
@Component
@org.springframework.core.annotation.Order(2)
public class DataInit implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInit.class);

    public static final String DEFAULT_PASSWORD = "123456";

    private final OrderRepository orderRepo;
    private final UserRepository userRepo;
    private final PasswordEncoder passwordEncoder;

    public DataInit(OrderRepository orderRepo,
                    UserRepository userRepo,
                    PasswordEncoder passwordEncoder) {
        this.orderRepo = orderRepo;
        this.userRepo = userRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        migratePasswords();
        if (userRepo.count() > 0) {
            return;
        }
        Order o = new Order();
        o.setOrderId("ORD-2024-001");
        o.setUserId("user1");
        o.setAmount(new BigDecimal("299.99"));
        o.setStatus("PAID");
        o.setLogistics("SF1234567890");
        o.setCreatedAt(LocalDateTime.now());
        orderRepo.save(o);

        saveUser("user1", "USER");
        saveUser("vip01", "VIP");
        saveUser("admin01", "ADMIN");
        log.info("已写入测试用户与订单，默认密码: {}", DEFAULT_PASSWORD);
    }

    private void saveUser(String userId, String role) {
        User u = new User();
        u.setUserId(userId);
        u.setRole(role);
        u.setPassword(passwordEncoder.encode(DEFAULT_PASSWORD));
        userRepo.save(u);
    }

    /** 为历史数据补全缺失密码 */
    private void migratePasswords() {
        String encoded = passwordEncoder.encode(DEFAULT_PASSWORD);
        userRepo.findAll().forEach(u -> {
            String pwd = u.getPassword();
            if (pwd == null || pwd.isBlank() || pwd.contains("placeholder")) {
                u.setPassword(encoded);
                userRepo.save(u);
                log.info("已为用户 {} 设置默认密码（BCrypt）", u.getUserId());
            }
        });
    }
}
