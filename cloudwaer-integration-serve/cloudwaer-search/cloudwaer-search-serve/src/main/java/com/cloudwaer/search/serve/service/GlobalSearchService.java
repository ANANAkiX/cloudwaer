package com.cloudwaer.search.serve.service;

import com.cloudwaer.search.api.dto.GlobalSearchResultDTO;

/**
 * 全局检索聚合服务。
 *
 * @author cloudwaer
 */
public interface GlobalSearchService {

	/**
	 * 聚合各模块检索结果。
	 * @param keyword 关键词
	 * @param modules 逗号分隔模块过滤，可空
	 * @param sourceKeys 逗号分隔 source 过滤，可空
	 * @param types 逗号分隔 action,list,detail，可空
	 * @param limit 每组上限，空用配置默认
	 */
	GlobalSearchResultDTO search(String keyword, String modules, String sourceKeys, String types, Integer limit);

}
