-- =============================================================
-- 全量转储：cloudwaer_mq（MQ 模块独立库）
-- 表：mq_config（连接配置，自 cloudwaer.sys_mq_config 迁入）、mq_message_log（消息日志）
-- 生成：2026-12-30（与 db/changes/mq-standalone-db-20261230.sql 同步）
-- =============================================================

CREATE DATABASE IF NOT EXISTS `cloudwaer_mq` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE `cloudwaer_mq`;

DROP TABLE IF EXISTS `mq_config`;
CREATE TABLE `mq_config`  (
  `id` bigint NOT NULL COMMENT '主键ID',
  `name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '配置名称',
  `management_url` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'Management API 地址（如 http://localhost:15672）',
  `username` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '连接账号',
  `password` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '连接密码（暂存明文）',
  `description` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '描述',
  `is_active` tinyint NOT NULL DEFAULT 0 COMMENT '是否激活：1-激活（全局仅一条），0-未激活',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `create_user` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '创建人',
  `update_time` datetime NOT NULL COMMENT '更新时间',
  `update_user` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '更新人',
  `status` int NOT NULL DEFAULT 1 COMMENT '状态：0-删除，1-有效，2-无效',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_is_active`(`is_active` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'MQ 连接配置表' ROW_FORMAT = DYNAMIC;

DROP TABLE IF EXISTS `mq_message_log`;
CREATE TABLE `mq_message_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `log_type` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '日志类型：send-发送，consume-消费，exec-执行',
  `topic` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '主题/路由键',
  `tag` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '标签',
  `payload` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '消息体（超长截断）',
  `result` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '结果：success-成功，failed-失败',
  `error_msg` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '错误信息',
  `source` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '来源（应用名/发送方）',
  `consumer` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '消费方',
  `detail` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '执行上下文 JSON（instanceId/nodeId 等）',
  `cost_ms` int NULL DEFAULT NULL COMMENT '耗时（毫秒）',
  `create_time` datetime NOT NULL COMMENT '记录时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_type_time`(`log_type` ASC, `create_time` ASC) USING BTREE,
  INDEX `idx_topic`(`topic` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'MQ 消息日志（发送/消费/执行）' ROW_FORMAT = DYNAMIC;

-- 默认连接配置（本机 RabbitMQ，随迁移带入）
INSERT INTO `mq_config` (`id`, `name`, `management_url`, `username`, `password`, `description`, `is_active`, `create_time`, `create_user`, `update_time`, `update_user`, `status`) VALUES
(2026121400000000020, '本机 RabbitMQ', 'http://localhost:15672', 'guest', 'guest', '本地开发默认 broker', 1, '2026-12-14 20:52:00', 'system', '2026-12-14 20:52:00', 'system', 1);
