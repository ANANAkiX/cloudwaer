/*
 Navicat Premium Dump SQL

 Source Server         : 本地my_sql
 Source Server Type    : MySQL
 Source Server Version : 80018 (8.0.18)
 Source Host           : localhost:3306
 Source Schema         : cloudwaer_job

 Target Server Type    : MySQL
 Target Server Version : 80018 (8.0.18)
 File Encoding         : 65001

 Date: 27/12/2026 00:22:52
*/

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for job_group
-- ----------------------------
DROP TABLE IF EXISTS `job_group`;
CREATE TABLE `job_group`  (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `app_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '执行器AppName',
  `title` varchar(12) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '执行器名称',
  `address_type` tinyint(4) NOT NULL DEFAULT 0 COMMENT '执行器地址类型：0=自动注册、1=手动录入',
  `address_list` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '执行器地址列表，多地址逗号分隔',
  `update_time` datetime NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 8 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of job_group
-- ----------------------------
INSERT INTO `job_group` VALUES (1, 'xxl-job-executor-sample', '通用执行器Sample', 0, NULL, '2026-12-27 00:22:43');
INSERT INTO `job_group` VALUES (2, 'xxl-job-executor-sample-ai', 'AI执行器Sample', 0, NULL, '2026-12-27 00:22:43');
INSERT INTO `job_group` VALUES (3, 'cloudwaer-blog-serve', '博客服务', 0, NULL, '2026-12-27 00:22:43');
INSERT INTO `job_group` VALUES (4, 'cloudwaer-search-serve', '检索服务', 0, 'http://192.168.1.16:6002/', '2026-12-27 00:22:43');
INSERT INTO `job_group` VALUES (5, 'cloudwaer-job-serve', '调度中心', 0, 'http://192.168.1.16:6009/', '2026-12-27 00:22:43');
INSERT INTO `job_group` VALUES (6, 'cloudwaer-admin-serve', '管理服务', 0, NULL, '2026-12-27 00:22:43');
INSERT INTO `job_group` VALUES (7, 'cloudwaer-workflow-serve', 'cloudwaer-wo', 0, 'http://192.168.1.16:6003/', '2026-12-27 00:22:43');

-- ----------------------------
-- Table structure for job_info
-- ----------------------------
DROP TABLE IF EXISTS `job_info`;
CREATE TABLE `job_info`  (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `job_group` int(11) NOT NULL COMMENT '执行器主键ID',
  `job_desc` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `add_time` datetime NULL DEFAULT NULL,
  `update_time` datetime NULL DEFAULT NULL,
  `author` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '作者',
  `alarm_email` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '报警邮件',
  `schedule_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'NONE' COMMENT '调度类型',
  `schedule_conf` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '调度配置，值含义取决于调度类型',
  `misfire_strategy` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'DO_NOTHING' COMMENT '调度过期策略',
  `executor_route_strategy` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '执行器路由策略',
  `executor_handler` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '执行器任务handler',
  `executor_param` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '执行器任务参数',
  `executor_block_strategy` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '阻塞处理策略',
  `executor_timeout` int(11) NOT NULL DEFAULT 0 COMMENT '任务执行超时时间，单位秒',
  `executor_fail_retry_count` int(11) NOT NULL DEFAULT 0 COMMENT '失败重试次数',
  `glue_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'GLUE类型',
  `glue_source` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT 'GLUE源代码',
  `glue_remark` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'GLUE备注',
  `glue_updatetime` datetime NULL DEFAULT NULL COMMENT 'GLUE更新时间',
  `child_jobid` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '子任务ID，多个逗号分隔',
  `trigger_status` tinyint(4) NOT NULL DEFAULT 0 COMMENT '调度状态：0-停止，1-运行',
  `trigger_last_time` bigint(13) NOT NULL DEFAULT 0 COMMENT '上次调度时间',
  `trigger_next_time` bigint(13) NOT NULL DEFAULT 0 COMMENT '下次调度时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 24 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of job_info
-- ----------------------------
INSERT INTO `job_info` VALUES (1, 1, '示例任务01', '2026-12-26 05:21:48', '2026-12-26 05:21:48', 'XXL', '', 'CRON', '0 0 0 * * ? *', 'DO_NOTHING', 'FIRST', 'demoJobHandler', '', 'SERIAL_EXECUTION', 0, 0, 'BEAN', '', 'GLUE代码初始化', '2026-12-26 05:21:48', '', 0, 0, 0);
INSERT INTO `job_info` VALUES (2, 2, 'Ollama示例任务01', '2026-12-26 05:21:48', '2026-12-26 05:21:48', 'XXL', '', 'NONE', '', 'DO_NOTHING', 'FIRST', 'ollamaJobHandler', '{\n    \"input\": \"慢SQL问题分析思路\",\n    \"prompt\": \"你是一个研发工程师，擅长解决技术类问题。\"\n}', 'SERIAL_EXECUTION', 0, 0, 'BEAN', '', 'GLUE代码初始化', '2026-12-26 05:21:48', '', 0, 0, 0);
INSERT INTO `job_info` VALUES (3, 2, 'Dify示例任务', '2026-12-26 05:21:48', '2026-12-26 05:21:48', 'XXL', '', 'NONE', '', 'DO_NOTHING', 'FIRST', 'difyWorkflowJobHandler', '{\n    \"inputs\":{\n        \"input\":\"查询班级各学科前三名\"\n    },\n    \"user\": \"xxl-job\"\n}', 'SERIAL_EXECUTION', 0, 0, 'BEAN', '', 'GLUE代码初始化', '2026-12-26 05:21:48', '', 0, 0, 0);
INSERT INTO `job_info` VALUES (4, 3, '博客文章热度校准', '2026-12-26 06:27:58', '2026-12-26 21:31:08', 'admin', NULL, 'CRON', '0 15 * * * ?', 'FIRE_ONCE_NOW', 'FIRST', 'blogHeatRefreshHandler', '', 'SERIAL_EXECUTION', 0, 0, 'BEAN', NULL, NULL, '2026-12-26 06:27:58', NULL, 1, 1798301700000, 1798305300000);
INSERT INTO `job_info` VALUES (5, 4, '检索源全量同步(ES)', '2026-12-26 06:38:09', '2026-12-26 21:31:08', 'system', NULL, 'FIX_RATE', '300', 'FIRE_ONCE_NOW', 'FIRST', 'searchEsSyncHandler', '', 'SERIAL_EXECUTION', 0, 0, 'BEAN', NULL, NULL, '2026-12-26 06:38:09', NULL, 1, 1798301881997, 1798302181997);
INSERT INTO `job_info` VALUES (6, 6, '请求日志清理(MySQL+ES)', '2026-12-26 06:38:09', '2026-12-26 21:31:08', 'system', NULL, 'CRON', '0 10 3 * * ?', 'FIRE_ONCE_NOW', 'FIRST', 'requestLogCleanHandler', '', 'SERIAL_EXECUTION', 0, 0, 'BEAN', NULL, NULL, '2026-12-26 06:38:09', NULL, 1, 1798293781997, 1798312200000);
INSERT INTO `job_info` VALUES (7, 5, '调度执行日志清理(job_log)', '2026-12-26 06:38:09', '2026-12-26 21:31:08', 'system', NULL, 'CRON', '0 20 3 * * ?', 'FIRE_ONCE_NOW', 'FIRST', 'jobLogCleanHandler', '', 'SERIAL_EXECUTION', 0, 0, 'BEAN', NULL, NULL, '2026-12-26 06:38:09', NULL, 1, 1798293781997, 1798312800000);
INSERT INTO `job_info` VALUES (10, 7, 'wf-task-timeout-43949d57d62a493f82777cc02634d4b8', '2026-12-26 23:58:26', '2026-12-26 23:58:39', 'system', '', 'CRON', '25 58 0 27 12 ? 2026', 'DO_NOTHING', 'FIRST', 'workflowTaskTimeoutHandler', '43949d57d62a493f82777cc02634d4b8', 'SERIAL_EXECUTION', 0, 0, 'BEAN', NULL, 'once-job', NULL, NULL, 0, 0, 1798304305601);
INSERT INTO `job_info` VALUES (11, 7, 'wf-task-timeout-1631c9308d6744b4be8aef8307307b1f', '2026-12-26 23:59:36', '2026-12-26 23:59:37', 'system', '', 'CRON', '36 59 0 27 12 ? 2026', 'DO_NOTHING', 'FIRST', 'workflowTaskTimeoutHandler', '1631c9308d6744b4be8aef8307307b1f', 'SERIAL_EXECUTION', 0, 0, 'BEAN', NULL, 'once-job', NULL, NULL, 0, 0, 1798304376310);
INSERT INTO `job_info` VALUES (12, 7, 'workflow-def-expire-2136854521500053506', '2026-12-26 23:59:54', '2026-12-27 00:00:02', 'system', '', 'CRON', '53 2 0 27 12 ? 2026', 'DO_NOTHING', 'FIRST', 'workflowDefExpireHandler', '2136854521500053506', 'SERIAL_EXECUTION', 0, 0, 'BEAN', NULL, 'once-job', NULL, NULL, 0, 0, 1798300973000);
INSERT INTO `job_info` VALUES (13, 7, 'workflow-def-expire-2136857162951110657', '2026-12-27 00:10:24', '2026-12-27 00:10:42', 'system', '', 'CRON', '22 40 0 27 12 ? 2026', 'DO_NOTHING', 'FIRST', 'workflowDefExpireHandler', '2136857162951110657', 'SERIAL_EXECUTION', 0, 0, 'BEAN', NULL, 'once-job', NULL, NULL, 0, 0, 1798303222000);
INSERT INTO `job_info` VALUES (14, 7, 'wf-task-timeout-cdf0a09fc6094356bf6811e7c8b2ef00', '2026-12-27 00:10:24', '2026-12-27 00:10:42', 'system', '', 'CRON', '23 10 1 27 12 ? 2026', 'DO_NOTHING', 'FIRST', 'workflowTaskTimeoutHandler', 'cdf0a09fc6094356bf6811e7c8b2ef00', 'SERIAL_EXECUTION', 0, 0, 'BEAN', NULL, 'once-job', NULL, NULL, 0, 0, 1798305023831);
INSERT INTO `job_info` VALUES (15, 7, 'wf-task-timeout-043acb90483b419d966d8f2cfee237e5', '2026-12-27 00:10:52', '2026-12-27 00:10:52', 'system', '', 'CRON', '52 10 1 27 12 ? 2026', 'DO_NOTHING', 'FIRST', 'workflowTaskTimeoutHandler', '043acb90483b419d966d8f2cfee237e5', 'SERIAL_EXECUTION', 0, 0, 'BEAN', NULL, 'once-job', NULL, NULL, 0, 0, 1798305052340);
INSERT INTO `job_info` VALUES (16, 7, 'wf-task-timeout-9effca3fcdff4e7ebd08b4543033a36c', '2026-12-27 00:11:39', '2026-12-27 00:11:39', 'system', '', 'CRON', '38 11 1 27 12 ? 2026', 'DO_NOTHING', 'FIRST', 'workflowTaskTimeoutHandler', '9effca3fcdff4e7ebd08b4543033a36c', 'SERIAL_EXECUTION', 0, 0, 'BEAN', NULL, 'once-job', NULL, NULL, 0, 0, 1798305098840);
INSERT INTO `job_info` VALUES (17, 7, 'workflow-def-expire-2136858100487106562', '2026-12-27 00:14:07', '2026-12-27 00:17:59', 'system', '', 'CRON', '6 54 0 27 12 ? 2026', 'DO_NOTHING', 'FIRST', 'workflowDefExpireHandler', '2136858100487106562', 'SERIAL_EXECUTION', 0, 0, 'BEAN', NULL, 'once-job', NULL, NULL, 0, 0, 1798304046000);
INSERT INTO `job_info` VALUES (18, 7, 'workflow-def-expire-2136858339726012418', '2026-12-27 00:15:23', '2026-12-27 00:17:46', 'system', '', 'CRON', '3 5 1 27 12 ? 2026', 'DO_NOTHING', 'FIRST', 'workflowDefExpireHandler', '2136858339726012418', 'SERIAL_EXECUTION', 0, 0, 'BEAN', NULL, 'once-job', NULL, NULL, 0, 0, 1798304703000);
INSERT INTO `job_info` VALUES (19, 7, 'workflow-def-expire-2136859015382241282', '2026-12-27 00:17:46', '2026-12-27 00:17:46', 'system', '', 'CRON', '44 37 0 27 12 ? 2026', 'DO_NOTHING', 'FIRST', 'workflowDefExpireHandler', '2136859015382241282', 'SERIAL_EXECUTION', 0, 0, 'BEAN', NULL, 'once-job', NULL, NULL, 1, 0, 1798303064000);
INSERT INTO `job_info` VALUES (20, 7, 'workflow-def-expire-2136859016795721730', '2026-12-27 00:17:46', '2026-12-27 00:17:46', 'system', '', 'CRON', '44 42 0 27 12 ? 2026', 'DO_NOTHING', 'FIRST', 'workflowDefExpireHandler', '2136859016795721730', 'SERIAL_EXECUTION', 0, 0, 'BEAN', NULL, 'once-job', NULL, NULL, 1, 0, 1798303364000);
INSERT INTO `job_info` VALUES (21, 7, 'workflow-def-expire-2136859018943205377', '2026-12-27 00:17:46', '2026-12-27 00:17:46', 'system', '', 'CRON', '45 17 1 27 12 ? 2026', 'DO_NOTHING', 'FIRST', 'workflowDefExpireHandler', '2136859018943205377', 'SERIAL_EXECUTION', 0, 0, 'BEAN', NULL, 'once-job', NULL, NULL, 1, 0, 1798305465000);
INSERT INTO `job_info` VALUES (22, 7, 'wf-task-timeout-8da5237d6c15411f906da6f10c8931a8', '2026-12-27 00:17:54', '2026-12-27 00:17:54', 'system', '', 'CRON', '53 17 1 27 12 ? 2026', 'DO_NOTHING', 'FIRST', 'workflowTaskTimeoutHandler', '8da5237d6c15411f906da6f10c8931a8', 'SERIAL_EXECUTION', 0, 0, 'BEAN', NULL, 'once-job', NULL, NULL, 1, 0, 1798305473815);
INSERT INTO `job_info` VALUES (23, 7, 'wf-task-timeout-ee34697594314e659bc5c849854ead93', '2026-12-27 00:17:54', '2026-12-27 00:17:54', 'system', '', 'CRON', '54 17 1 27 12 ? 2026', 'DO_NOTHING', 'FIRST', 'workflowTaskTimeoutHandler', 'ee34697594314e659bc5c849854ead93', 'SERIAL_EXECUTION', 0, 0, 'BEAN', NULL, 'once-job', NULL, NULL, 1, 0, 1798305474008);

-- ----------------------------
-- Table structure for job_lock
-- ----------------------------
DROP TABLE IF EXISTS `job_lock`;
CREATE TABLE `job_lock`  (
  `lock_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '锁名称',
  PRIMARY KEY (`lock_name`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of job_lock
-- ----------------------------
INSERT INTO `job_lock` VALUES ('schedule_lock');

-- ----------------------------
-- Table structure for job_log
-- ----------------------------
DROP TABLE IF EXISTS `job_log`;
CREATE TABLE `job_log`  (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `job_group` int(11) NOT NULL COMMENT '执行器主键ID',
  `job_id` int(11) NOT NULL COMMENT '任务，主键ID',
  `executor_address` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '执行器地址，本次执行的地址',
  `executor_handler` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '执行器任务handler',
  `executor_param` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '执行器任务参数',
  `executor_sharding_param` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '执行器任务分片参数，格式如 1/2',
  `executor_fail_retry_count` int(11) NOT NULL DEFAULT 0 COMMENT '失败重试次数',
  `trigger_time` datetime NULL DEFAULT NULL COMMENT '调度-时间',
  `trigger_code` int(11) NOT NULL COMMENT '调度-结果',
  `trigger_msg` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '调度-日志',
  `handle_time` datetime NULL DEFAULT NULL COMMENT '执行-时间',
  `handle_code` int(11) NOT NULL COMMENT '执行-状态',
  `handle_msg` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '执行-日志',
  `alarm_status` tinyint(4) NOT NULL DEFAULT 0 COMMENT '告警状态：0-默认、1-无需告警、2-告警成功、3-告警失败',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `I_trigger_time`(`trigger_time` ASC) USING BTREE,
  INDEX `I_handle_code`(`handle_code` ASC) USING BTREE,
  INDEX `I_jobid_jobgroup`(`job_id` ASC, `job_group` ASC) USING BTREE,
  INDEX `I_job_id`(`job_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 60 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of job_log
-- ----------------------------
INSERT INTO `job_log` VALUES (1, 3, 4, NULL, 'blogHeatRefreshHandler', '', NULL, 0, '2026-12-26 06:29:26', 500, '任务触发类型：手动触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：null<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>调度失败：执行器地址为空<br><br>', '2026-12-26 23:59:01', 200, '', 2);
INSERT INTO `job_log` VALUES (3, 6, 6, 'http://192.168.1.16:6007/', 'requestLogCleanHandler', '', NULL, 0, '2026-12-26 06:56:33', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6007/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6007/<br>code：200<br>msg：null', '2026-12-26 06:56:33', 200, '', 0);
INSERT INTO `job_log` VALUES (4, 5, 7, 'http://192.168.1.16:6009/', 'jobLogCleanHandler', '', NULL, 0, '2026-12-26 06:56:33', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6009/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6009/<br>code：200<br>msg：null', '2026-12-26 06:56:33', 200, '', 0);
INSERT INTO `job_log` VALUES (5, 3, 4, 'http://192.168.1.16:6001/', 'blogHeatRefreshHandler', '', NULL, 0, '2026-12-26 06:56:33', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6001/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6001/<br>code：200<br>msg：null', '2026-12-26 06:56:33', 200, '', 0);
INSERT INTO `job_log` VALUES (6, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 20:53:10', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 20:53:12', 200, '', 0);
INSERT INTO `job_log` VALUES (7, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 20:58:10', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 20:58:20', 200, '', 0);
INSERT INTO `job_log` VALUES (8, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 21:03:10', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 21:03:17', 200, '', 0);
INSERT INTO `job_log` VALUES (9, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 21:08:10', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 21:08:16', 200, '', 0);
INSERT INTO `job_log` VALUES (10, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 21:13:10', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 21:13:16', 200, '', 0);
INSERT INTO `job_log` VALUES (11, 3, 4, NULL, 'blogHeatRefreshHandler', '', NULL, 0, '2026-12-26 21:15:00', 500, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：null<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>调度失败：执行器地址为空<br><br>', NULL, 0, NULL, 2);
INSERT INTO `job_log` VALUES (12, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 21:18:10', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 21:18:16', 200, '', 0);
INSERT INTO `job_log` VALUES (13, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 21:23:10', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 21:23:14', 200, '', 0);
INSERT INTO `job_log` VALUES (14, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 21:28:11', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 21:28:14', 200, '', 0);
INSERT INTO `job_log` VALUES (15, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 21:33:10', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 21:33:14', 200, '', 0);
INSERT INTO `job_log` VALUES (16, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 21:38:11', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 21:38:15', 200, '', 0);
INSERT INTO `job_log` VALUES (17, 4, 5, NULL, 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 21:43:10', 500, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：null<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>调度失败：执行器地址为空<br><br>', NULL, 0, NULL, 2);
INSERT INTO `job_log` VALUES (18, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 21:48:10', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 21:48:13', 200, '', 0);
INSERT INTO `job_log` VALUES (19, 4, 5, NULL, 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 21:53:10', 500, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：null<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>调度失败：执行器地址为空<br><br>', NULL, 0, NULL, 2);
INSERT INTO `job_log` VALUES (20, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 21:58:10', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 21:58:13', 200, '', 0);
INSERT INTO `job_log` VALUES (21, 6, 6, 'http://192.168.1.16:6007/', 'requestLogCleanHandler', '', NULL, 0, '2026-12-26 22:03:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6007/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6007/<br>code：200<br>msg：null', '2026-12-26 22:03:01', 200, '', 0);
INSERT INTO `job_log` VALUES (22, 5, 7, 'http://192.168.1.16:6009/', 'jobLogCleanHandler', '', NULL, 0, '2026-12-26 22:03:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6009/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6009/<br>code：200<br>msg：null', '2026-12-26 22:03:01', 200, '', 0);
INSERT INTO `job_log` VALUES (23, 3, 4, 'http://192.168.1.16:6001/', 'blogHeatRefreshHandler', '', NULL, 0, '2026-12-26 22:03:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6001/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6001/<br>code：200<br>msg：null', '2026-12-26 22:03:01', 200, '', 0);
INSERT INTO `job_log` VALUES (24, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 22:03:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 22:03:03', 200, '', 0);
INSERT INTO `job_log` VALUES (25, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 22:08:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 22:08:02', 200, '', 0);
INSERT INTO `job_log` VALUES (26, 2, 3, NULL, 'difyWorkflowJobHandler', '', NULL, 0, '2026-12-26 22:12:44', 500, '任务触发类型：手动触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：null<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>调度失败：执行器地址为空<br><br>', NULL, 0, NULL, 2);
INSERT INTO `job_log` VALUES (27, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 22:13:02', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 22:13:03', 200, '', 0);
INSERT INTO `job_log` VALUES (28, 6, 6, 'http://192.168.1.16:6007/', 'requestLogCleanHandler', '', NULL, 0, '2026-12-26 22:13:15', 200, '任务触发类型：手动触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6007/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6007/<br>code：200<br>msg：null', '2026-12-26 22:13:15', 200, '', 0);
INSERT INTO `job_log` VALUES (29, 6, 6, 'http://192.168.1.16:6007/', 'requestLogCleanHandler', '', NULL, 0, '2026-12-26 22:13:34', 200, '任务触发类型：手动触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6007/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6007/<br>code：200<br>msg：null', '2026-12-26 22:13:34', 200, '', 0);
INSERT INTO `job_log` VALUES (30, 6, 6, 'http://192.168.1.16:6007/', 'requestLogCleanHandler', '', NULL, 0, '2026-12-26 22:14:33', 200, '任务触发类型：手动触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6007/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6007/<br>code：200<br>msg：null', '2026-12-26 22:14:48', 200, '', 0);
INSERT INTO `job_log` VALUES (31, 3, 4, 'http://192.168.1.16:6001/', 'blogHeatRefreshHandler', '', NULL, 0, '2026-12-26 22:15:00', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6001/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6001/<br>code：200<br>msg：null', '2026-12-26 22:15:00', 200, '', 0);
INSERT INTO `job_log` VALUES (32, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 22:18:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 22:18:02', 200, '', 0);
INSERT INTO `job_log` VALUES (33, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 22:23:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 22:23:02', 200, '', 0);
INSERT INTO `job_log` VALUES (34, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 22:28:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 22:28:02', 200, '', 0);
INSERT INTO `job_log` VALUES (35, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 22:33:02', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 22:33:02', 200, '', 0);
INSERT INTO `job_log` VALUES (36, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 22:38:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 22:38:03', 200, '', 0);
INSERT INTO `job_log` VALUES (37, 5, 7, 'http://192.168.1.16:6009/', 'jobLogCleanHandler', '', NULL, 0, '2026-12-26 22:38:52', 200, '任务触发类型：手动触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6009/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6009/<br>code：200<br>msg：null', '2026-12-26 22:38:52', 200, '', 0);
INSERT INTO `job_log` VALUES (38, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 22:43:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 22:43:02', 200, '', 0);
INSERT INTO `job_log` VALUES (39, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 22:48:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 22:48:02', 200, '', 0);
INSERT INTO `job_log` VALUES (40, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 22:53:02', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 22:53:03', 200, '', 0);
INSERT INTO `job_log` VALUES (41, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 22:58:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 22:58:02', 200, '', 0);
INSERT INTO `job_log` VALUES (42, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 23:03:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 23:03:02', 200, '', 0);
INSERT INTO `job_log` VALUES (43, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 23:08:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 23:08:02', 200, '', 0);
INSERT INTO `job_log` VALUES (44, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 23:13:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 23:13:02', 200, '', 0);
INSERT INTO `job_log` VALUES (45, 3, 4, NULL, 'blogHeatRefreshHandler', '', NULL, 0, '2026-12-26 23:15:00', 500, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：null<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>调度失败：执行器地址为空<br><br>', NULL, 0, NULL, 2);
INSERT INTO `job_log` VALUES (46, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 23:18:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 23:18:02', 200, '', 0);
INSERT INTO `job_log` VALUES (47, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 23:23:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 23:23:02', 200, '', 0);
INSERT INTO `job_log` VALUES (48, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 23:28:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 23:28:02', 200, '', 0);
INSERT INTO `job_log` VALUES (49, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 23:33:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 23:33:02', 200, '', 0);
INSERT INTO `job_log` VALUES (50, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 23:38:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 23:38:02', 200, '', 0);
INSERT INTO `job_log` VALUES (51, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 23:43:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 23:43:02', 200, '', 0);
INSERT INTO `job_log` VALUES (52, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 23:48:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 23:48:02', 200, '', 0);
INSERT INTO `job_log` VALUES (53, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 23:53:02', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 23:53:03', 200, '', 0);
INSERT INTO `job_log` VALUES (54, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-26 23:58:02', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-26 23:58:03', 200, '', 0);
INSERT INTO `job_log` VALUES (55, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-27 00:03:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-27 00:03:02', 200, '', 0);
INSERT INTO `job_log` VALUES (56, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-27 00:08:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-27 00:08:02', 200, '', 0);
INSERT INTO `job_log` VALUES (57, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-27 00:13:01', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-27 00:13:02', 200, '', 0);
INSERT INTO `job_log` VALUES (58, 3, 4, NULL, 'blogHeatRefreshHandler', '', NULL, 0, '2026-12-27 00:15:00', 500, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：null<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>调度失败：执行器地址为空<br><br>', NULL, 0, NULL, 2);
INSERT INTO `job_log` VALUES (59, 4, 5, 'http://192.168.1.16:6002/', 'searchEsSyncHandler', '', NULL, 0, '2026-12-27 00:18:02', 200, '任务触发类型：Cron触发<br>调度机器：192.168.1.16<br>执行器-注册方式：自动注册<br>执行器-地址列表：[http://192.168.1.16:6002/]<br>路由策略：第一个<br>阻塞处理策略：单机串行<br>任务超时时间：0<br>失败重试次数：0<br><br><span style=\"color:#00c0ef;\" > >>>>>>>>>>>触发调度<<<<<<<<<<< </span><br>触发调度：<br>address：http://192.168.1.16:6002/<br>code：200<br>msg：null', '2026-12-27 00:18:03', 200, '', 0);

-- ----------------------------
-- Table structure for job_log_report
-- ----------------------------
DROP TABLE IF EXISTS `job_log_report`;
CREATE TABLE `job_log_report`  (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `trigger_day` datetime NULL DEFAULT NULL COMMENT '调度-时间',
  `running_count` int(11) NOT NULL DEFAULT 0 COMMENT '运行中-日志数量',
  `suc_count` int(11) NOT NULL DEFAULT 0 COMMENT '执行成功-日志数量',
  `fail_count` int(11) NOT NULL DEFAULT 0 COMMENT '执行失败-日志数量',
  `update_time` datetime NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `i_trigger_day`(`trigger_day` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 5 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of job_log_report
-- ----------------------------
INSERT INTO `job_log_report` VALUES (1, '2026-12-26 00:00:00', 0, 48, 5, NULL);
INSERT INTO `job_log_report` VALUES (2, '2026-12-25 00:00:00', 0, 0, 0, NULL);
INSERT INTO `job_log_report` VALUES (3, '2026-12-24 00:00:00', 0, 0, 0, NULL);
INSERT INTO `job_log_report` VALUES (4, '2026-12-27 00:00:00', 0, 4, 1, NULL);

-- ----------------------------
-- Table structure for job_logglue
-- ----------------------------
DROP TABLE IF EXISTS `job_logglue`;
CREATE TABLE `job_logglue`  (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `job_id` int(11) NOT NULL COMMENT '任务，主键ID',
  `glue_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'GLUE类型',
  `glue_source` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT 'GLUE源代码',
  `glue_remark` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'GLUE备注',
  `add_time` datetime NULL DEFAULT NULL,
  `update_time` datetime NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of job_logglue
-- ----------------------------

-- ----------------------------
-- Table structure for job_registry
-- ----------------------------
DROP TABLE IF EXISTS `job_registry`;
CREATE TABLE `job_registry`  (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `registry_group` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `registry_key` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `registry_value` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `update_time` datetime NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `i_g_k_v`(`registry_group` ASC, `registry_key` ASC, `registry_value` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1171 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of job_registry
-- ----------------------------
INSERT INTO `job_registry` VALUES (105, 'EXECUTOR', 'cloudwaer-job-serve', 'http://192.168.1.16:6009/', '2026-12-27 00:22:45');
INSERT INTO `job_registry` VALUES (643, 'EXECUTOR', 'cloudwaer-search-serve', 'http://192.168.1.16:6002/', '2026-12-27 00:22:52');
INSERT INTO `job_registry` VALUES (1138, 'EXECUTOR', 'cloudwaer-workflow-serve', 'http://192.168.1.16:6003/', '2026-12-27 00:22:30');

-- ----------------------------
-- Table structure for job_user
-- ----------------------------
DROP TABLE IF EXISTS `job_user`;
CREATE TABLE `job_user`  (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '账号',
  `password` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '密码',
  `role` tinyint(4) NOT NULL COMMENT '角色：0-普通用户、1-管理员',
  `permission` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '权限：执行器ID列表，多个逗号分割',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `i_username`(`username` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of job_user
-- ----------------------------
INSERT INTO `job_user` VALUES (1, 'admin', 'e10adc3949ba59abbe56e057f20f883e', 1, NULL);

SET FOREIGN_KEY_CHECKS = 1;
