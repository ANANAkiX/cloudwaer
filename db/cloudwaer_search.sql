/*
 Navicat Premium Dump SQL

 Source Server         : 本地my_sql
 Source Server Type    : MySQL
 Source Server Version : 80018 (8.0.18)
 Source Host           : localhost:3306
 Source Schema         : cloudwaer_search

 Target Server Type    : MySQL
 Target Server Version : 80018 (8.0.18)
 File Encoding         : 65001

 Date: 29/11/2026 00:43:11
*/

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for search_field
-- ----------------------------
DROP TABLE IF EXISTS `search_field`;
CREATE TABLE `search_field`  (
  `id` bigint(20) NOT NULL,
  `source_key` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '→ search_source.source_key',
  `field_key` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '逻辑字段：permissionName/permissionCode/title/...',
  `column_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '业务表列名，like 引擎用；es 可空',
  `label` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '设置页文案',
  `match_mode` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'contains' COMMENT 'exact|prefix|contains',
  `boost` int(11) NOT NULL DEFAULT 10 COMMENT '命中加权',
  `enabled` tinyint(4) NOT NULL DEFAULT 1 COMMENT '1-参与检索 0-不参与',
  `sort` int(11) NOT NULL DEFAULT 0,
  `create_time` datetime NOT NULL,
  `create_user` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `update_time` datetime NOT NULL,
  `update_user` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `status` tinyint(4) NOT NULL DEFAULT 1,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_source_field`(`source_key` ASC, `field_key` ASC) USING BTREE,
  INDEX `idx_source`(`source_key` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '可检索字段配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of search_field
-- ----------------------------
INSERT INTO `search_field` VALUES (2200000000000000101, 'admin.permission', 'permissionName', 'permission_name', '权限名称', 'contains', 20, 1, 1, '2026-11-28 22:48:43', 'system', '2026-11-28 22:48:43', 'system', 1);
INSERT INTO `search_field` VALUES (2200000000000000102, 'admin.permission', 'permissionCode', 'permission_code', '权限码', 'contains', 30, 1, 2, '2026-11-28 22:48:43', 'system', '2026-11-28 22:48:43', 'system', 1);
INSERT INTO `search_field` VALUES (2200000000000000103, 'admin.permission', 'description', 'description', '描述', 'contains', 5, 0, 3, '2026-11-28 22:48:43', 'system', '2026-11-28 22:48:43', 'system', 1);
INSERT INTO `search_field` VALUES (2200000000000000111, 'wiki.doc', 'title', 'title', '标题', 'contains', 30, 1, 1, '2026-11-28 23:28:30', 'system', '2026-11-28 23:28:30', 'system', 1);
INSERT INTO `search_field` VALUES (2200000000000000112, 'wiki.doc', 'summary', 'summary', '摘要', 'contains', 15, 1, 2, '2026-11-28 23:28:30', 'system', '2026-11-28 23:28:30', 'system', 1);
INSERT INTO `search_field` VALUES (2200000000000000113, 'wiki.doc', 'content', 'content', '正文', 'contains', 8, 0, 3, '2026-11-28 23:28:30', 'system', '2026-11-28 23:28:30', 'system', 1);
INSERT INTO `search_field` VALUES (2200000000000000121, 'wiki.space', 'name', 'name', '空间名称', 'contains', 20, 1, 1, '2026-11-28 23:28:30', 'system', '2026-11-28 23:28:30', 'system', 1);
INSERT INTO `search_field` VALUES (2200000000000000122, 'wiki.space', 'description', 'description', '描述', 'contains', 5, 0, 2, '2026-11-28 23:28:30', 'system', '2026-11-28 23:28:30', 'system', 1);
INSERT INTO `search_field` VALUES (2200000000000000211, 'blog.article', 'title', 'title', '标题', 'contains', 30, 1, 1, '2026-11-28 23:28:30', 'system', '2026-11-28 23:28:30', 'system', 1);
INSERT INTO `search_field` VALUES (2200000000000000212, 'blog.article', 'summary', 'summary', '摘要', 'contains', 15, 1, 2, '2026-11-28 23:28:30', 'system', '2026-11-28 23:28:30', 'system', 1);
INSERT INTO `search_field` VALUES (2200000000000000213, 'blog.article', 'content', 'content', '正文', 'contains', 8, 0, 3, '2026-11-28 23:28:30', 'system', '2026-11-28 23:28:30', 'system', 1);
INSERT INTO `search_field` VALUES (2200000000000000221, 'blog.tag', 'name', 'name', '标签名', 'contains', 20, 1, 1, '2026-11-28 23:28:30', 'system', '2026-11-28 23:28:30', 'system', 1);
INSERT INTO `search_field` VALUES (2200000000000000231, 'blog.category', 'name', 'name', '分类名', 'contains', 20, 1, 1, '2026-11-28 23:28:30', 'system', '2026-11-28 23:28:30', 'system', 1);

-- ----------------------------
-- Table structure for search_source
-- ----------------------------
DROP TABLE IF EXISTS `search_source`;
CREATE TABLE `search_source`  (
  `id` bigint(20) NOT NULL COMMENT '雪花ID',
  `source_key` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '全局唯一，如 admin.permission / wiki.doc',
  `module` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '模块：admin/wiki/blog/flowable/...',
  `source_type` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'action|list|detail —— 前端分组',
  `title` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '配置页展示名',
  `description` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '说明',
  `route_path` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '默认跳转 path，可含 {id}',
  `icon` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '前端图标名',
  `weight` int(11) NOT NULL DEFAULT 100 COMMENT '同组排序，越大越靠前',
  `enabled` tinyint(4) NOT NULL DEFAULT 1 COMMENT '1-启用 0-停用',
  `engine` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'like' COMMENT 'like|es|remote —— 检索实现提示',
  `index_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT 'engine=es 时索引名',
  `permission_code` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '查看该源结果所需权限码，NULL=登录即可',
  `config_json` json NULL COMMENT '模块私有扩展',
  `create_time` datetime NOT NULL,
  `create_user` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `update_time` datetime NOT NULL,
  `update_user` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `status` tinyint(4) NOT NULL DEFAULT 1 COMMENT '0-删除 1-有效 2-无效',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_source_key`(`source_key` ASC) USING BTREE,
  INDEX `idx_module_enabled`(`module` ASC, `enabled` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '全局检索源配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of search_source
-- ----------------------------
INSERT INTO `search_source` VALUES (2200000000000000001, 'admin.permission', 'admin', 'action', '菜单权限', '权限名称 / 权限码等，来源 sys_permission', '/admin/permission', 'Key', 200, 1, 'like', NULL, NULL, '{\"owner\": \"cloudwaer-admin-serve\", \"feignPath\": \"/admin/internal/search\"}', '2026-11-28 22:48:43', 'system', '2026-11-28 22:48:43', 'system', 1);
INSERT INTO `search_source` VALUES (2200000000000000011, 'wiki.doc', 'wiki', 'detail', '知识库文档', 'wiki_doc 标题/摘要/正文', '/wiki/docmanagement', 'Document', 180, 1, 'like', NULL, NULL, '{\"owner\": \"cloudwaer-wiki-serve\"}', '2026-11-28 23:28:30', 'system', '2026-11-28 23:28:30', 'system', 1);
INSERT INTO `search_source` VALUES (2200000000000000012, 'wiki.space', 'wiki', 'list', '知识空间', 'wiki_space 名称', '/wiki/spacemanagement', 'Folder', 120, 1, 'like', NULL, NULL, '{\"owner\": \"cloudwaer-wiki-serve\"}', '2026-11-28 23:28:30', 'system', '2026-11-28 23:28:30', 'system', 1);
INSERT INTO `search_source` VALUES (2200000000000000021, 'blog.article', 'blog', 'detail', '博客文章', 'blog_article 标题/摘要/正文', '/blog/articlemanagement', 'Notebook', 170, 1, 'like', NULL, NULL, '{\"owner\": \"cloudwaer-blog-serve\"}', '2026-11-28 23:28:30', 'system', '2026-11-28 23:28:30', 'system', 1);
INSERT INTO `search_source` VALUES (2200000000000000022, 'blog.tag', 'blog', 'list', '博客标签', 'blog_tag 名称', '/blog/tagmanagement', 'PriceTag', 110, 1, 'like', NULL, NULL, '{\"owner\": \"cloudwaer-blog-serve\"}', '2026-11-28 23:28:30', 'system', '2026-11-28 23:28:30', 'system', 1);
INSERT INTO `search_source` VALUES (2200000000000000023, 'blog.category', 'blog', 'list', '博客分类', 'blog_category 名称', '/blog/categorymanagement', 'Menu', 100, 1, 'like', NULL, NULL, '{\"owner\": \"cloudwaer-blog-serve\"}', '2026-11-28 23:28:30', 'system', '2026-11-28 23:28:30', 'system', 1);

SET FOREIGN_KEY_CHECKS = 1;
