-- 回滚 V001：仅在确认没有依赖新增角色和生成列时执行。
-- 先恢复旧索引，再移除生成列；原有重复全局绑定不会被自动创建。
ALTER TABLE user_roles
    DROP INDEX uk_user_roles_scope,
    DROP COLUMN department_scope_key,
    ADD UNIQUE INDEX uk_user_roles_scope (user_id, role_id, department_id);

ALTER TABLE users
    MODIFY COLUMN password varchar(255) NOT NULL COMMENT '登录密码（需由认证模块按BCrypt哈希保存）';

DELETE FROM roles
WHERE code IN ('employee', 'admin')
  AND id NOT IN (SELECT role_id FROM user_roles)
  AND id NOT IN (SELECT role_id FROM role_departments);
