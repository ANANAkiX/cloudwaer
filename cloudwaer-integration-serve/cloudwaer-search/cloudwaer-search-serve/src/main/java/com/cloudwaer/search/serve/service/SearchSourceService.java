package com.cloudwaer.search.serve.service;

import com.cloudwaer.search.api.dto.SearchModuleOptionDTO;
import com.cloudwaer.search.api.dto.SearchSourceDTO;
import com.cloudwaer.search.api.dto.SearchSourceSaveDTO;
import java.util.List;

/**
 * 检索配置服务。
 *
 * @author cloudwaer
 */
public interface SearchSourceService {

	/**
	 * 全部检索源（含字段），按 module/weight 排序。
	 */
	List<SearchSourceDTO> listAll();

	/**
	 * 按模块过滤。
	 */
	List<SearchSourceDTO> listByModule(String module);

	/**
	 * 保存源 + 字段（存在则更新，字段全量替换）。
	 */
	Boolean save(SearchSourceSaveDTO dto);

	/**
	 * 启用/停用源。
	 */
	Boolean toggle(String sourceKey, Integer enabled);

	/**
	 * 加载启用中的源（聚合用），含 enabled 字段。
	 */
	List<SearchSourceDTO> listEnabled();

	/**
	 * 启用中的模块选项（@ 提及下拉）。
	 */
	List<SearchModuleOptionDTO> listEnabledModules();

}
