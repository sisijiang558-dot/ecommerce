-- =============================================================
-- 电商后端基础表结构（MySQL 8.0 / utf8mb4）
-- 数据库：ecommerce
-- 执行方式：mysql -u root -p < schema.sql
-- 所有语句可重复执行（IF NOT EXISTS）
-- =============================================================

CREATE DATABASE IF NOT EXISTS `ecommerce` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `ecommerce`;

-- -------------------------------------------------------------
-- 用户表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user` (
  `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username`      VARCHAR(50)     NOT NULL                COMMENT '登录名',
  `password`      VARCHAR(100)    NOT NULL                COMMENT '密码（BCrypt 等哈希后的值，禁止存明文）',
  `nickname`      VARCHAR(50)              DEFAULT NULL   COMMENT '昵称',
  `avatar`        VARCHAR(255)             DEFAULT NULL   COMMENT '头像地址',
  `status`        TINYINT         NOT NULL DEFAULT 1      COMMENT '状态：1 启用，0 禁用',
  `token_version` INT             NOT NULL DEFAULT 0      COMMENT 'Token 版本号，登出或改密时 +1，使旧 token 失效',
  `last_login_at` DATETIME                 DEFAULT NULL   COMMENT '最后登录时间',
  `created_at`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`       TINYINT         NOT NULL DEFAULT 0      COMMENT '逻辑删除：0 正常，1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_username` (`username`),
  KEY `idx_user_status` (`status`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '用户表';

-- -------------------------------------------------------------
-- 待办表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `todo` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id`     BIGINT UNSIGNED NOT NULL                COMMENT '所属用户 ID',
  `title`       VARCHAR(120)    NOT NULL                COMMENT '待办标题',
  `content`     TEXT                     DEFAULT NULL   COMMENT '详细内容',
  `status`      TINYINT         NOT NULL DEFAULT 0      COMMENT '状态：0 待办，1 已完成',
  `priority`    TINYINT         NOT NULL DEFAULT 2      COMMENT '优先级：1 高，2 中，3 低',
  `due_date`    DATETIME                 DEFAULT NULL   COMMENT '截止时间',
  `finished_at` DATETIME                 DEFAULT NULL   COMMENT '完成时间',
  `created_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`     TINYINT         NOT NULL DEFAULT 0      COMMENT '逻辑删除：0 正常，1 已删除',
  PRIMARY KEY (`id`),
  KEY `idx_todo_user_status` (`user_id`, `status`),
  KEY `idx_todo_due_date` (`due_date`),
  CONSTRAINT `fk_todo_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '待办表';

-- -------------------------------------------------------------
-- 增量迁移：为已存在的旧库补 token_version 列
-- 通过 information_schema 判断，可重复执行，不会因列已存在而报错
-- -------------------------------------------------------------
SET @has_token_version := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = 'ecommerce' AND TABLE_NAME = 'user' AND COLUMN_NAME = 'token_version'
);
SET @ddl := IF(@has_token_version = 0,
  'ALTER TABLE `user` ADD COLUMN `token_version` INT NOT NULL DEFAULT 0 COMMENT ''Token 版本号，登出或改密时 +1'' AFTER `status`',
  'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;