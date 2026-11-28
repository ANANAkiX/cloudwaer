package com.cloudwaer.search.api.dto;

import java.io.Serializable;
import lombok.Data;

/**
 * 可检索模块选项（@ 提及下拉）。
 *
 * @author cloudwaer
 */
@Data
public class SearchModuleOptionDTO implements Serializable {

	private static final long serialVersionUID = 1L;

	/** 模块标识，如 admin / wiki / blog */
	private String module;

	/** 展示名 */
	private String title;

	/** 启用中的检索源数量 */
	private int sourceCount;

	/** 可选图标 */
	private String icon;

}
