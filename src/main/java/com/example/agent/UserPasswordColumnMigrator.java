package com.example.agent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 启动时为旧库自动添加 {@code t_user.password} 列（JWT 改造后的 schema 升级）。
 */
@Component
@Order(1)
public class UserPasswordColumnMigrator implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(UserPasswordColumnMigrator.class);

    private final JdbcTemplate jdbcTemplate;

    public UserPasswordColumnMigrator(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        if (passwordColumnExists()) {
            return;
        }
        log.info("检测到 t_user 缺少 password 列，正在执行 schema 升级…");
        jdbcTemplate.execute("""
                ALTER TABLE t_user
                ADD COLUMN password VARCHAR(100) NULL COMMENT 'BCrypt 密码' AFTER role
                """);
        log.info("t_user.password 列已添加；DataInit 将为已有用户写入默认密码 123456");
    }

    private boolean passwordColumnExists() {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = 't_user'
                  AND COLUMN_NAME = 'password'
                """, Integer.class);
        return count != null && count > 0;
    }
}
