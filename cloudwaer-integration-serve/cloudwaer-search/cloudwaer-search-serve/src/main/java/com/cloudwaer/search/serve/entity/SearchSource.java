package com.cloudwaer.search.serve.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.cloudwaer.common.core.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 检索源配置实体。
 *
 * @author cloudwaer
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("search_source")
public class SearchSource extends BaseEntity {

	/** 全局唯一，如 admin.permission */
	private String sourceKey;

	/** admin/wiki/blog/... */
	private String module;

	/** action|list|detail */
	private String sourceType;

	private String title;

	private String description;

	private String routePath;

	private String icon;

	private Integer weight;

	private Integer enabled;

	/** like|es|remote */
	private String engine;

	private String indexName;

	private String permissionCode;

	/** 模块私有扩展 JSON */
	private String configJson;

}
