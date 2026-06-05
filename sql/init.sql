-- 智能客服工单项目 MySQL 初始化脚本
-- 执行: mysql -uroot -proot < sql/init.sql

CREATE DATABASE IF NOT EXISTS test1
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE test1;

-- 用户表
DROP TABLE IF EXISTS t_agent_trace;
DROP TABLE IF EXISTS t_conversation;
DROP TABLE IF EXISTS t_work_order;
DROP TABLE IF EXISTS t_order;
DROP TABLE IF EXISTS t_user;

CREATE TABLE t_user (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     VARCHAR(64)  NOT NULL COMMENT '业务用户ID',
    role        VARCHAR(32)  NOT NULL COMMENT '角色: USER/VIP/ADMIN',
    password    VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户';

-- 订单表
CREATE TABLE t_order (
    id          BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_id    VARCHAR(64)    NOT NULL COMMENT '订单号',
    user_id     VARCHAR(64)    NOT NULL COMMENT '下单用户ID',
    amount      DECIMAL(19, 2) NOT NULL COMMENT '金额',
    status      VARCHAR(32)    NOT NULL COMMENT '状态: PAID/SHIPPED/DELIVERED',
    logistics   VARCHAR(128)   DEFAULT NULL COMMENT '物流单号',
    created_at  DATETIME(6)    NOT NULL COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_id (order_id),
    KEY idx_order_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单';

-- 工单表
CREATE TABLE t_work_order (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    message_id  VARCHAR(64)  DEFAULT NULL COMMENT '幂等消息ID',
    order_id    VARCHAR(64)  NOT NULL COMMENT '关联订单号',
    user_id     VARCHAR(64)  NOT NULL COMMENT '提交用户ID',
    reason      VARCHAR(512) DEFAULT NULL COMMENT '原因',
    status      VARCHAR(32)  NOT NULL COMMENT '状态: PENDING/PROCESSING/COMPLETED/FAILED',
    create_time DATETIME(6)  NOT NULL COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_order (user_id, order_id),
    UNIQUE KEY uk_message_id (message_id),
    KEY idx_work_order_order_id (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='售后工单';

-- Agent 会话（服务端 UUID）
CREATE TABLE t_conversation (
    conversation_id VARCHAR(36)  NOT NULL COMMENT 'UUID 会话 ID',
    user_id         VARCHAR(64)  NOT NULL COMMENT '所属用户',
    title           VARCHAR(128) DEFAULT NULL COMMENT '会话标题',
    created_at      DATETIME(6)  NOT NULL COMMENT '创建时间',
    updated_at      DATETIME(6)  NOT NULL COMMENT '最近活跃',
    PRIMARY KEY (conversation_id),
    KEY idx_conv_user_updated (user_id, updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Agent 会话';

-- Agent 链路追踪（plan / tool / reflect）
CREATE TABLE t_agent_trace (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    trace_id        VARCHAR(64)  NOT NULL COMMENT '单次对话 traceId',
    conversation_id VARCHAR(128) DEFAULT NULL COMMENT '会话 ID',
    user_id         VARCHAR(64)  DEFAULT NULL COMMENT '用户 ID',
    iteration       INT          DEFAULT NULL COMMENT '循环轮次',
    phase           VARCHAR(32)  NOT NULL COMMENT 'RUN_START/PLAN/TOOL/EXECUTE/REFLECT/RUN_END',
    tool_name       VARCHAR(64)  DEFAULT NULL COMMENT '工具名',
    payload         TEXT         COMMENT 'JSON 摘要',
    duration_ms     BIGINT       DEFAULT NULL COMMENT '耗时毫秒',
    created_at      DATETIME(6)  NOT NULL COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_trace_id (trace_id),
    KEY idx_conv_created (conversation_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Agent trace';

-- 测试数据
-- 默认密码 123456；若仅执行本脚本，请启动应用一次由 DataInit 写入 BCrypt，或自行 encode 后填入
INSERT INTO t_user (user_id, role, password) VALUES
    ('user1', 'USER', '$2a$10$placeholder-run-app-or-bcrypt-123456'),
    ('vip01', 'VIP', '$2a$10$placeholder-run-app-or-bcrypt-123456'),
    ('admin01', 'ADMIN', '$2a$10$placeholder-run-app-or-bcrypt-123456');

INSERT INTO t_order (order_id, user_id, amount, status, logistics, created_at) VALUES
    ('ORD-2024-001', 'user1', 299.99, 'PAID', 'SF1234567890', NOW(6));

INSERT INTO t_order (order_id, user_id, amount, status, logistics, created_at) VALUES
    ('ORD-2024-002', 'user1', 3999.99, 'PAID', 'SF1234567891', NOW(6));
