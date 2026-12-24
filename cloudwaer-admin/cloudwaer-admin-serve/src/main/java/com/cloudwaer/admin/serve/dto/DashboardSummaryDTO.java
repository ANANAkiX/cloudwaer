package com.cloudwaer.admin.serve.dto;

import lombok.Data;

import java.util.List;

/**
 * 首页数据大屏·平台侧统计
 *
 * @author cloudwaer
 */
@Data
public class DashboardSummaryDTO {

	/**
	 * 在线数（有效 Token 会话数）
	 */
	private Long onlineUsers;

	/**
	 * 用户总数
	 */
	private Long totalUsers;

	/**
	 * 动态网关路由数
	 */
	private Long gatewayRoutes;

	/**
	 * 当前用户未读站内信
	 */
	private Long unreadMessages;

	/**
	 * 近 7 日新增用户趋势（含当日）
	 */
	private List<DailyCountDTO> userTrend;

	/**
	 * 按日计数点
	 */
	@Data
	public static class DailyCountDTO {

		private String date;

		private Long count;

	}

}
