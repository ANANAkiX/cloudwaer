package com.cloudwaer.search.api.spi;

import com.cloudwaer.search.api.dto.ModuleSearchRequestDTO;
import com.cloudwaer.search.api.dto.ModuleSearchResultDTO;

/**
 * 业务模块检索提供方 SPI。
 *
 * <p>
 * 各业务模块（admin/wiki/blog…）实现本接口并注册为 Spring Bean；聚合器按 module 分发。 单体与微服务均可通过本地 Bean 装配；后续可再加
 * Feign 实现，契约不变。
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

}
