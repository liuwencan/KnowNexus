/*
 Navicat Premium Dump SQL

 Source Server         : 本地
 Source Server Type    : MySQL
 Source Server Version : 80026 (8.0.26)
 Source Host           : localhost:3306
 Source Schema         : knowhub

 Target Server Type    : MySQL
 Target Server Version : 80026 (8.0.26)
 File Encoding         : 65001

 Date: 27/11/2026 16:57:30
*/

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for departments
-- ----------------------------
DROP TABLE IF EXISTS `departments`;
CREATE TABLE `departments`  (
                                `id` bigint UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '部门主键',
                                `parent_id` bigint UNSIGNED NULL DEFAULT NULL COMMENT '父部门ID，顶级为NULL',
                                `name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '部门名称',
                                `path` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '层级路径，如 /1/3/7/，用于前缀匹配',
                                `sort_order` int NOT NULL DEFAULT 0 COMMENT '同级排序',
                                `status` tinyint UNSIGNED NOT NULL DEFAULT 1 COMMENT '状态：0禁用，1启用',
                                `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                `deleted_at` datetime(3) NULL DEFAULT NULL COMMENT '删除时间',
                                PRIMARY KEY (`id`) USING BTREE,
                                INDEX `idx_departments_parent`(`parent_id` ASC) USING BTREE,
                                INDEX `idx_departments_path`(`path` ASC) USING BTREE,
                                INDEX `idx_departments_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '企业内部部门表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for document
-- ----------------------------
DROP TABLE IF EXISTS `document`;
CREATE TABLE `document`  (
                             `doc_id` bigint NOT NULL AUTO_INCREMENT COMMENT '文档ID',
                             `doc_title` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '文档标题',
                             `expire_date` date NULL DEFAULT NULL COMMENT '文档失效日期',
                             `status` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '状态：INIT, UPLOADED, CONVERTING, CONVERTED, CHUNKED, VECTOR_STORED',
                             `description` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '文档描述',
                             `knowledge_base_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '知识库类型：DOCUMENT_SEARCH, DATA_QUERY',
                             `extension` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '扩展字段，保存JSON字符串',
                             `current_version_id` bigint NULL DEFAULT NULL COMMENT '当前激活版本ID，指向 document_version.version_id',
                             `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                             `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
                             `lock_version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
                             `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '是否删除：0-未删除，1-已删除',
                             PRIMARY KEY (`doc_id`) USING BTREE,
                             INDEX `idx_status`(`status` ASC) USING BTREE,
                             INDEX `idx_status_doc_id`(`status` ASC, `doc_id` ASC) USING BTREE,
                             INDEX `idx_created_at`(`created_at` ASC) USING BTREE,
                             CONSTRAINT `ck_document_status` CHECK (`status` in (_utf8mb4'INIT',_utf8mb4'UPLOADED',_utf8mb4'CONVERTING',_utf8mb4'CONVERTED',_utf8mb4'CHUNKED',_utf8mb4'VECTOR_STORED'))
) ENGINE = InnoDB AUTO_INCREMENT = 10 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '知识文档表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for document_acl
-- ----------------------------
DROP TABLE IF EXISTS `document_acl`;
CREATE TABLE `document_acl`  (
                                 `id` bigint NOT NULL AUTO_INCREMENT,
                                 `doc_id` bigint NOT NULL,
                                 `principal_type` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'USER, DEPT, GROUP, ROLE, ORG',
                                 `principal_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
                                 `action` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'READ',
                                 `effect` varchar(8) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'ALLOW',
                                 `include_children` tinyint NOT NULL DEFAULT 0,
                                 `valid_from` datetime NULL DEFAULT NULL,
                                 `valid_to` datetime NULL DEFAULT NULL,
                                 `created_by` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
                                 `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                 PRIMARY KEY (`id`) USING BTREE,
                                 UNIQUE INDEX `uk_doc_principal_action`(`doc_id` ASC, `principal_type` ASC, `principal_id` ASC, `action` ASC) USING BTREE,
                                 INDEX `idx_principal`(`principal_type` ASC, `principal_id` ASC, `action` ASC) USING BTREE,
                                 CONSTRAINT `fk_acl_doc` FOREIGN KEY (`doc_id`) REFERENCES `document` (`doc_id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for document_segment
-- ----------------------------
DROP TABLE IF EXISTS `document_segment`;
CREATE TABLE `document_segment`  (
                                     `id` bigint NOT NULL AUTO_INCREMENT COMMENT '片段ID',
                                     `text` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '文本内容',
                                     `chunk_id` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '分片ID',
                                     `metadata` varchar(2048) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '元数据',
                                     `document_id` bigint NOT NULL COMMENT '所属文档ID',
                                     `document_version` bigint NULL DEFAULT NULL COMMENT '所属文档版本ID（document_version.version_id）',
                                     `chunk_order` int NOT NULL COMMENT '顺序',
                                     `embedding_id` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '嵌入ID',
                                     `status` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '状态：STORED, VECTOR_STORED',
                                     `skip_embedding` int NULL DEFAULT NULL COMMENT '是否跳过嵌入生成',
                                     `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                                     `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
                                     `lock_version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
                                     `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '是否删除：0-未删除，1-已删除',
                                     PRIMARY KEY (`id`) USING BTREE,
                                     INDEX `idx_document_id`(`document_id` ASC) USING BTREE,
                                     INDEX `idx_document_id_chunk_order`(`document_id` ASC, `chunk_order` ASC) USING BTREE,
                                     INDEX `idx_document_status_skip`(`document_id` ASC, `status` ASC, `skip_embedding` ASC) USING BTREE,
                                     INDEX `idx_document_version`(`document_version` ASC) USING BTREE,
                                     INDEX `idx_status`(`status` ASC) USING BTREE,
                                     CONSTRAINT `fk_document_segment_doc` FOREIGN KEY (`document_id`) REFERENCES `document` (`doc_id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
                                     CONSTRAINT `ck_document_segment_status` CHECK ((`status` is null) or (`status` in (_utf8mb4'STORED',_utf8mb4'VECTOR_STORED')))
) ENGINE = InnoDB AUTO_INCREMENT = 29 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '知识片段表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for document_version
-- ----------------------------
DROP TABLE IF EXISTS `document_version`;
CREATE TABLE `document_version`  (
                                     `version_id` bigint NOT NULL AUTO_INCREMENT COMMENT '版本ID',
                                     `doc_id` bigint NOT NULL COMMENT '关联文档ID（document.doc_id）',
                                     `version` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '1.0.0' COMMENT '版本号（语义化版本，如 1.0.0）',
                                     `doc_url` varchar(2048) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '该版本文档URL（MinIO原始文件）',
                                     `converted_doc_url` varchar(2048) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '该版本转换后的文档URL',
                                     `content_hash` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '该版本文档内容哈希值（SHA-256）',
                                     `status` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '版本状态：UPLOADED, CONVERTING, CONVERTED, CHUNKED, VECTOR_STORED, STORED',
                                     `upload_user` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '该版本上传用户',
                                     `changelog` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '版本变更说明',
                                     `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                                     `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
                                     `lock_version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
                                     `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '是否删除：0-未删除，1-已删除',
                                     PRIMARY KEY (`version_id`) USING BTREE,
                                     UNIQUE INDEX `uk_doc_version`(`doc_id` ASC, `version` ASC) USING BTREE,
                                     INDEX `idx_doc_id`(`doc_id` ASC) USING BTREE,
                                     INDEX `idx_content_hash`(`content_hash` ASC) USING BTREE,
                                     CONSTRAINT `fk_document_version_doc` FOREIGN KEY (`doc_id`) REFERENCES `document` (`doc_id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
                                     CONSTRAINT `ck_document_version_status` CHECK (`status` in (_utf8mb4'UPLOADED',_utf8mb4'CONVERTING',_utf8mb4'CONVERTED',_utf8mb4'CHUNKED',_utf8mb4'VECTOR_STORED',_utf8mb4'STORED',_utf8mb4'DEACTIVATED'))
) ENGINE = InnoDB AUTO_INCREMENT = 6 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '文档版本表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for role_departments
-- ----------------------------
DROP TABLE IF EXISTS `role_departments`;
CREATE TABLE `role_departments`  (
                                     `role_id` bigint UNSIGNED NOT NULL COMMENT '角色ID',
                                     `department_id` bigint UNSIGNED NOT NULL COMMENT '部门ID',
                                     `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '绑定时间',
                                     PRIMARY KEY (`role_id`, `department_id`) USING BTREE,
                                     INDEX `idx_role_departments_dept`(`department_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '角色-部门关联表：角色可作用的部门范围' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for roles
-- ----------------------------
DROP TABLE IF EXISTS `roles`;
CREATE TABLE `roles`  (
                          `id` bigint UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '角色主键',
                          `code` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '角色编码，如 admin、employee',
                          `name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '角色显示名',
                          `description` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '角色说明',
                          `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                          `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                          PRIMARY KEY (`id`) USING BTREE,
                          UNIQUE INDEX `uk_roles_code`(`code` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '角色表' ROW_FORMAT = Dynamic;

INSERT INTO `roles` (`code`, `name`, `description`) VALUES
('employee', '普通员工', '自助注册用户的默认角色'),
('admin', '系统管理员', '系统超级管理员，拥有全部权限');

-- ----------------------------
-- Table structure for table_meta
-- ----------------------------
DROP TABLE IF EXISTS `table_meta`;
CREATE TABLE `table_meta`  (
                               `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
                               `table_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '表名',
                               `description` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '表描述',
                               `create_sql` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '建表语句',
                               `columns_info` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '字段信息（JSON格式）',
                               `version_id` bigint NULL DEFAULT NULL COMMENT '关联的文档版本ID（document_version.version_id），DATA_QUERY 多版本管理使用',
                               `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                               `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
                               `lock_version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
                               `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '是否删除：0-未删除，1-已删除',
                               PRIMARY KEY (`id`) USING BTREE,
                               UNIQUE INDEX `uk_table_name`(`table_name` ASC) USING BTREE,
                               INDEX `idx_version_id`(`version_id` ASC) USING BTREE,
                               INDEX `idx_created_at`(`created_at` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '表元数据表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for user_roles
-- ----------------------------
DROP TABLE IF EXISTS `user_roles`;
CREATE TABLE `user_roles`  (
                               `id` bigint UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
                               `user_id` bigint UNSIGNED NOT NULL COMMENT '用户ID',
                               `role_id` bigint UNSIGNED NOT NULL COMMENT '角色ID',
                               `department_id` bigint UNSIGNED NULL DEFAULT NULL COMMENT '角色生效部门，NULL表示全局',
                               `department_scope_key` bigint UNSIGNED GENERATED ALWAYS AS (COALESCE(`department_id`, 0)) STORED COMMENT '唯一约束用作用域键，0表示全局',
                               `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '绑定时间',
                               PRIMARY KEY (`id`) USING BTREE,
                               UNIQUE INDEX `uk_user_roles_scope`(`user_id` ASC, `role_id` ASC, `department_scope_key` ASC) USING BTREE,
                               INDEX `idx_user_roles_role`(`role_id` ASC) USING BTREE,
                               INDEX `idx_user_roles_dept`(`department_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户角色关联表（支持部门范围）' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for users
-- ----------------------------
DROP TABLE IF EXISTS `users`;
CREATE TABLE `users`  (
                          `id` bigint UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '用户主键',
                          `employee_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '员工工号',
                          `username` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '登录账号',
                          `real_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '员工姓名',
                          `password` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '登录密码（BCrypt哈希值）',
                          `department_id` bigint UNSIGNED NULL DEFAULT NULL COMMENT '所属主部门ID',
                          `avatar_url` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '头像地址',
                          `status` tinyint UNSIGNED NOT NULL DEFAULT 1 COMMENT '账号状态：0禁用，1启用，2锁定',
                          `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                          `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                          `deleted_at` datetime(3) NULL DEFAULT NULL COMMENT '删除时间',
                          PRIMARY KEY (`id`) USING BTREE,
                          UNIQUE INDEX `uk_users_employee_no`(`employee_no` ASC) USING BTREE,
                          UNIQUE INDEX `uk_users_username`(`username` ASC) USING BTREE,
                          INDEX `idx_users_department_status`(`department_id` ASC, `status` ASC) USING BTREE,
                          INDEX `idx_users_status`(`status` ASC) USING BTREE,
                          INDEX `idx_users_deleted_at`(`deleted_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '企业内部用户表' ROW_FORMAT = Dynamic;

SET FOREIGN_KEY_CHECKS = 1;

CREATE TABLE `chat_conversation` (
                                     `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
                                     `conversation_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '会话唯一标识',
                                     `user_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '用户ID',
                                     `kb_id` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '关联知识库ID（起步可单库，保留扩展）',
                                     `title` varchar(512) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '会话标题',
                                     `message_count` int NOT NULL DEFAULT 0 COMMENT '消息数量',
                                     `last_message_at` datetime(3) DEFAULT NULL COMMENT '最后消息时间',
                                     `last_message_preview` varchar(256) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '最后消息摘要',
                                     `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'active' COMMENT '状态：active/archived',
                                     `lock_version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
                                     `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '是否删除：0-未删除 1-已删除',
                                     `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                     `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '修改时间',
                                     PRIMARY KEY (`id`),
                                     UNIQUE KEY `uk_conversation_id` (`conversation_id`),
                                     KEY `idx_user_updated` (`user_id`, `deleted`, `updated_at`),
                                     KEY `idx_kb` (`kb_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='AI对话会话表';

CREATE TABLE `chat_message` (
                                `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
                                `message_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '消息唯一标识',
                                `conversation_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '所属会话ID',
                                `role` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '角色：USER/ASSISTANT',
                                `content` longtext COLLATE utf8mb4_unicode_ci COMMENT '消息内容',
                                `transform_content` longtext COLLATE utf8mb4_unicode_ci COMMENT '改写后内容（注明场景）',
                                `prompt_tokens` int DEFAULT NULL COMMENT '输入token',
                                `completion_tokens` int DEFAULT NULL COMMENT '输出token',
                                `model_name` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '使用的模型',
                                `latency_ms` int DEFAULT NULL COMMENT '生成耗时ms',
                                `rag_references` json DEFAULT NULL COMMENT 'RAG引用快照',
                                `metadata` json DEFAULT NULL COMMENT '扩展元数据',
                                `cache_hit` tinyint NOT NULL DEFAULT 0 COMMENT '是否命中缓存',
                                `helpful` tinyint DEFAULT NULL COMMENT '评价：NULL未评/1有帮助/0无帮助',
                                `feedback_comment` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
                                `feedback_at` datetime(3) DEFAULT NULL COMMENT '评价时间',
                                `lock_version` int NOT NULL DEFAULT 0,
                                `deleted` tinyint NOT NULL DEFAULT 0,
                                `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
                                `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
                                PRIMARY KEY (`id`),
                                UNIQUE KEY `uk_message_id` (`message_id`),
                                KEY `idx_conv_id` (`conversation_id`, `deleted`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='AI对话消息表';