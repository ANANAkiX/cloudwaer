package com.cloudwaer.search.api.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 聚合器 → 业务模块的检索请求。
 *
 * @author cloudwaer
 */
@Data
public class ModuleSearchRequestDTO implements Serializable {

	private static final long serialVersionUID = 1L;

	private String keyword;

	private Long userId;

	private String username;

	/**
	 * 当前用户权限码（聚合器在请求线程取好后传入；模块检索勿再读 ThreadLocal）
	 */
	private List<String> permissions;

	/** 本模块被允许的 sourceKey 列表 */
	private List<String> sourceKeys;

	/** 参与匹配的逻辑字段 */
	private List<String> fieldKeys;

	/** fieldKey → exact|prefix|contains */
	private Map<String, String> matchModes;

	/** fieldKey → boost */
	private Map<String, Integer> boosts;

	/** 本模块返回上限 */
	private int limit = 10;

	/** 可选类型过滤 */
	private List<String> types;

	private String traceId;

}
