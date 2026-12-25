package com.cloudwaer.search.api.dto;

import java.io.Serializable;
import java.util.Map;
import lombok.Data;

/**
 * 全局检索命中条目（前端唯一条目结构）。
 *
 * @author cloudwaer
 */
@Data
public class SearchHitDTO implements Serializable {

	private static final long serialVersionUID = 1L;

	/** 业务主键（字符串，避免前端精度丢失） */
	private String id;

	/** 检索源 key，如 admin.permission */
	private String sourceKey;

	/** 模块：admin/wiki/blog/... */
	private String module;

	/** action|list|detail */
	private String sourceType;

	/** 展示标题 */
	private String title;

	/** 摘要片段 */
	private String snippet;

	/** 点击跳转前端 path */
	private String route;

	/** 相关度 0~1 */
	private Double score;

	/** 图标名 */
	private String icon;

	/** 扩展字段 */
	private Map<String, Object> extra;

	/** 可检索正文（导出/ES 索引用，不参与前端展示） */
	private String content;

}
