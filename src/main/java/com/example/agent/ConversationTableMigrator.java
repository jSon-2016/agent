package com.example.agent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 启动时确保 {@code t_conversation} 表存在（旧库升级）。
 */
@Component
@Order(2)
public class ConversationTableMigrator implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(ConversationTableMigrator.class);

    private final JdbcTemplate jdbcTemplate;

    public ConversationTableMigrator(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        if (tableExists()) {
            return;
        }
        log.info("检测到缺少 t_conversation 表，正在创建…");
        jdbcTemplate.execute("""
                CREATE TABLE t_conversation (
                    conversation_id VARCHAR(36)  NOT NULL COMMENT 'UUID 会话 ID',
                    user_id         VARCHAR(64)  NOT NULL COMMENT '所属用户',
                    title           VARCHAR(128) DEFAULT NULL COMMENT '会话标题',
                    created_at      DATETIME(6)  NOT NULL COMMENT '创建时间',
                    updated_at      DATETIME(6)  NOT NULL COMMENT '最近活跃',
                    PRIMARY KEY (conversation_id),
                    KEY idx_conv_user_updated (user_id, updated_at)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Agent 会话'
                """);
        log.info("t_conversation 表已创建");
    }

    private boolean tableExists() {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM information_schema.TABLES
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = 't_conversation'
                """, Integer.class);
        return count != null && count > 0;
    }
}
