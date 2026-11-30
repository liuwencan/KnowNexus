-- V001: 初始化认证角色并保证全局角色绑定唯一。
-- 执行前检查重复的全局绑定；若查询返回记录，先由管理员确认并清理重复数据：
-- SELECT user_id, role_id, COUNT(*) AS duplicate_count
-- FROM user_roles
-- WHERE department_id IS NULL
-- GROUP BY user_id, role_id
-- HAVING COUNT(*) > 1;
--
-- 现有 users.password 若存放明文，部署 BCrypt 登录代码前必须通过受控流程重置或重新建档。
-- 本迁移不读取、输出或尝试转换未知密码，也不删除用户数据。

ALTER TABLE users
    MODIFY COLUMN password varchar(255) NOT NULL COMMENT '登录密码（BCrypt哈希值）';

ALTER TABLE user_roles
    DROP INDEX uk_user_roles_scope,
    ADD COLUMN department_scope_key bigint UNSIGNED
        GENERATED ALWAYS AS (COALESCE(department_id, 0)) STORED
        COMMENT '唯一约束用作用域键，0表示全局',
    ADD UNIQUE INDEX uk_user_roles_scope (user_id, role_id, department_scope_key);

INSERT IGNORE INTO roles (code, name, description)
VALUES ('employee', '普通员工', '自助注册用户的默认角色'),
       ('admin', '系统管理员', '系统超级管理员，拥有全部权限');
