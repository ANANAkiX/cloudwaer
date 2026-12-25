package com.cloudwaer.search.api.dto;

import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 检索源配置（含字段开关）。
 *
 * @author cloudwaer
 */
@Data
public class SearchSourceDTO implements Serializable {

	private static final long serialVersionUID = 1L;

	private String id;

	private String sourceKey;

	private String module;

	/** action|list|detail */
	private String sourceType;

	private String title;

	private String description;

	private String routePath;

	private String icon;

	private Integer weight;

	private Integer enabled;

	private String engine;

	private String indexName;

	private String permissionCode;

	/** 模块私有扩展 JSON（owner / feignPath 等） */
	private String configJson;

	private List<SearchFieldDTO> fields;

}
