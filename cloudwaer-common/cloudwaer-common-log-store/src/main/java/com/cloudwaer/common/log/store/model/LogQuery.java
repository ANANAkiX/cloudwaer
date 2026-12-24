package com.cloudwaer.common.log.store.model;

import lombok.Data;

/**
 * 请求日志查询条件（MySQL / ES 通用）
 */
@Data
public class LogQuery {

	/**
	 * 当前页（从 1 开始）
	 */
	private Long current = 1L;

	/**
	 * 每页条数
	 */
	private Long size = 10L;

	/**
	 * 服务名精确筛选
	 */
	private String service;

	/**
	 * 级别筛选：debug / info / error / exception
	 */
	private String level;

	/**
	 * 关键字（模糊匹配 ip / uri / className / methodName / error）
	 */
	private String keyword;

	/**
	 * 起始时间（epoch 毫秒）
	 */
	private Long startTime;

	/**
	 * 结束时间（epoch 毫秒）
	 */
	private Long endTime;

}
