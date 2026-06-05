-- 为已有库补充 JWT 登录所需的 password 列（在 test1 库执行）
-- mysql -uroot -proot test1 < sql/migrate-add-user-password.sql

USE test1;

ALTER TABLE t_user
    ADD COLUMN password VARCHAR(100) NULL COMMENT 'BCrypt 密码' AFTER role;

-- 应用启动后 DataInit 会将空/placeholder 密码更新为 123456 的 BCrypt
