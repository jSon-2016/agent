-- 已有 test1 库时执行，为工单表增加幂等字段与唯一约束
USE test1;

ALTER TABLE t_work_order
    ADD COLUMN message_id VARCHAR(64) NULL COMMENT '幂等消息ID' AFTER id;

ALTER TABLE t_work_order
    ADD UNIQUE KEY uk_user_order (user_id, order_id);

ALTER TABLE t_work_order
    ADD UNIQUE KEY uk_message_id (message_id);
