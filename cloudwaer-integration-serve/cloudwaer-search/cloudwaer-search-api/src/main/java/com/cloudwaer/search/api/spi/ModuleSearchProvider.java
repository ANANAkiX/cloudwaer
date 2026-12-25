package com.cloudwaer.search.api.spi;

import com.cloudwaer.search.api.dto.ExportRequestDTO;
import com.cloudwaer.search.api.dto.ModuleSearchRequestDTO;
import com.cloudwaer.search.api.dto.ModuleSearchResultDTO;
import com.cloudwaer.search.api.dto.SearchHitDTO;
import java.util.Collections;
import java.util.List;

/**
 * 业务模块检索提供方 SPI。
 *
 * <p>
 * 各业务模块（admin/wiki/blog…）实现本接口并注册为 Spring Bean；聚合器按 module 分发。 单体与微服务均可通过本地 Bean
 * 装配；微服务下聚合器无本地 Bean 时回退到各服务的 /{module}/internal/search HTTP 接口。
 * </p>
 *
 * @author cloudwaer
 */
public interface ModuleSearchProvider {

	/**
	 * 本提供方负责的模块标识，须与 search_source.module 一致。
	 */
	String getModule();

	/**
	 * 执行模块内检索；仅返回 sourceKeys 范围内的命中。
	 */
	ModuleSearchResultDTO search(ModuleSearchRequestDTO request);

	/**
	 * 导出检索源全量文档（分页），供 ES 定时同步。 默认空实现——未实现的模块不参与 ES 同步。
	 * @param sourceKey 检索源 key
	 * @param offset 起始位置
	 * @param limit 条数上限
	 */
	default List<SearchHitDTO> export(String sourceKey, int offset, int limit) {
		return Collections.emptyList();
	}

}
