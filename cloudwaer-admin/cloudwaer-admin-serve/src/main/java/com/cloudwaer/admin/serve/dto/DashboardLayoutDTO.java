package com.cloudwaer.admin.serve.dto;

import lombok.Data;

import java.util.List;

/**
 * 数据大屏布局（sys_setting: dashboard.layout）
 *
 * <p>
 * scope 预留：当前仅 GLOBAL（服务器设置里的默认布局）；后续扩展 USER（sys_user 表增加用户级布局配置）。
 * </p>
 *
 * @author cloudwaer
 */
@Data
public class DashboardLayoutDTO {

	private Integer version = 1;

	/**
	 * 布局范围：GLOBAL=全局默认（服务器设置）；USER=用户级（预留，后续扩展 sys_user）
	 */
	private String scope = "GLOBAL";

	/**
	 * 值来源：DB=已保存的自定义布局；DEFAULT=代码默认
	 */
	private String source;

	/**
	 * 是否已支持用户级配置（当前 false，预留入口）
	 */
	private Boolean userConfigurable = false;

	private List<DashboardLayoutItemDTO> items;

}
