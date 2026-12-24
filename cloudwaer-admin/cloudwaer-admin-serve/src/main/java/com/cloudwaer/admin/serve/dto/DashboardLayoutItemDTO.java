package com.cloudwaer.admin.serve.dto;

import lombok.Data;

/**
 * 数据大屏布局项
 *
 * @author cloudwaer
 */
@Data
public class DashboardLayoutItemDTO {

	/**
	 * 组件键：onlineUsers / totalUsers / systemMonitor / workflow / blogLatest
	 */
	private String key;

	/**
	 * 栅格宽度（12 列制）
	 */
	private Integer span;

	/**
	 * 是否展示
	 */
	private Boolean visible;

}
