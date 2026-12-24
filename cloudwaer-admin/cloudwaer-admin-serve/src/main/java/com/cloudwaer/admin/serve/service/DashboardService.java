package com.cloudwaer.admin.serve.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cloudwaer.admin.serve.dto.DashboardLayoutDTO;
import com.cloudwaer.admin.serve.dto.DashboardLayoutItemDTO;
import com.cloudwaer.admin.serve.dto.DashboardSummaryDTO;
import com.cloudwaer.admin.serve.entity.GatewayRoute;
import com.cloudwaer.admin.serve.entity.User;
import com.cloudwaer.admin.serve.mapper.GatewayRouteMapper;
import com.cloudwaer.admin.serve.mapper.UserMapper;
import com.cloudwaer.common.core.config.JwtProperties;
import com.cloudwaer.common.core.exception.BusinessException;
import com.cloudwaer.common.core.service.GlobalSettingService;
import com.cloudwaer.common.core.util.RedisUtil;
import com.cloudwaer.common.core.util.SecurityContextUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 首页数据大屏：布局读写（sys_setting）+ 平台统计聚合。
 *
 * <p>
 * 布局存储于全局设置键 {@code dashboard.layout}（服务器设置）；scope 预留 USER，后续扩展 sys_user 用户级配置。 业务侧统计（工作流
 * / Sentinel / 博客）由各模块自己的 dashboard 接口提供，前端并行聚合。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
@Service
public class DashboardService {

	/**
	 * 大屏组件键白名单
	 */
	public static final Set<String> WIDGET_KEYS = Set.of("onlineUsers", "totalUsers", "systemMonitor", "workflow",
			"blogLatest");

	/**
	 * 允许的栅格宽度（12 列制）
	 */
	public static final Set<Integer> ALLOWED_SPANS = Set.of(3, 4, 5, 6, 7, 8, 12);

	private static final int MAX_ITEMS = 10;

	@Autowired
	private GlobalSettingService globalSettingService;

	@Autowired
	private SysSettingService sysSettingService;

	@Autowired
	private UserMapper userMapper;

	@Autowired
	private GatewayRouteMapper gatewayRouteMapper;

	@Autowired
	private MessageService messageService;

	@Autowired
	private RedisUtil redisUtil;

	@Autowired
	private JwtProperties jwtProperties;

	@Autowired
	private ObjectMapper objectMapper;

	/**
	 * 读取布局：已保存用 DB 值，否则回落代码默认
	 */
	public DashboardLayoutDTO getLayout() {
		String json = globalSettingService.getRaw(GlobalSettingService.KEY_DASHBOARD_LAYOUT);
		if (!StringUtils.hasText(json)) {
			return withSource(defaultLayout(), "DEFAULT");
		}
		try {
			DashboardLayoutDTO layout = objectMapper.readValue(json, DashboardLayoutDTO.class);
			normalize(layout);
			return withSource(layout, "DB");
		}
		catch (Exception e) {
			log.warn("dashboard.layout 解析失败，回落代码默认布局", e);
			return withSource(defaultLayout(), "DEFAULT");
		}
	}

	/**
	 * 保存布局并立即发布为全局默认（写 sys_setting + 快照广播）
	 */
	public void saveLayout(DashboardLayoutDTO layout) {
		validate(layout);
		normalize(layout);
		try {
			String json = objectMapper.writeValueAsString(layout);
			sysSettingService.saveAndPublish(GlobalSettingService.KEY_DASHBOARD_LAYOUT, json);
		}
		catch (Exception e) {
			throw new BusinessException("布局序列化失败");
		}
	}

	/**
	 * 恢复代码默认布局（清空设置并发布）
	 */
	public void resetLayout() {
		sysSettingService.resetAndPublish(GlobalSettingService.KEY_DASHBOARD_LAYOUT);
	}

	/**
	 * 平台侧统计：在线会话、用户总数与 7 日趋势、网关路由、未读站内信
	 */
	public DashboardSummaryDTO summary() {
		DashboardSummaryDTO dto = new DashboardSummaryDTO();
		dto.setOnlineUsers(redisUtil.countKeys(jwtProperties.getRedisKeyPrefix() + "*"));
		dto.setTotalUsers(userMapper.selectCount(new LambdaQueryWrapper<>()));
		dto.setGatewayRoutes(gatewayRouteMapper.selectCount(new LambdaQueryWrapper<>()));
		Long userId = SecurityContextUtil.getCurrentUserId();
		dto.setUnreadMessages(userId == null ? 0L : messageService.unreadCount(userId));
		dto.setUserTrend(buildUserTrend());
		return dto;
	}

	/**
	 * 代码默认布局：KPI 双列 → 系统监控/工作流双列 → 博客最新通栏
	 */
	public static DashboardLayoutDTO defaultLayout() {
		DashboardLayoutDTO layout = new DashboardLayoutDTO();
		layout.setVersion(1);
		layout.setScope("GLOBAL");
		layout.setUserConfigurable(false);
		List<DashboardLayoutItemDTO> items = new ArrayList<>();
		items.add(item("onlineUsers", 6, true));
		items.add(item("totalUsers", 6, true));
		items.add(item("systemMonitor", 7, true));
		items.add(item("workflow", 5, true));
		items.add(item("blogLatest", 12, true));
		layout.setItems(items);
		return layout;
	}

	private static DashboardLayoutItemDTO item(String key, int span, boolean visible) {
		DashboardLayoutItemDTO dto = new DashboardLayoutItemDTO();
		dto.setKey(key);
		dto.setSpan(span);
		dto.setVisible(visible);
		return dto;
	}

	private void validate(DashboardLayoutDTO layout) {
		if (layout == null || layout.getItems() == null || layout.getItems().isEmpty()) {
			throw new BusinessException("布局内容不能为空");
		}
		if (layout.getItems().size() > MAX_ITEMS) {
			throw new BusinessException("布局组件数量不能超过 " + MAX_ITEMS);
		}
		Set<String> seen = new HashSet<>();
		for (DashboardLayoutItemDTO it : layout.getItems()) {
			if (it == null || !WIDGET_KEYS.contains(it.getKey())) {
				throw new BusinessException("未知的大屏组件: " + (it == null ? null : it.getKey()));
			}
			if (!seen.add(it.getKey())) {
				throw new BusinessException("布局组件重复: " + it.getKey());
			}
			if (it.getSpan() == null || !ALLOWED_SPANS.contains(it.getSpan())) {
				throw new BusinessException("组件宽度不合法: " + it.getKey());
			}
			if (it.getVisible() == null) {
				throw new BusinessException("组件显隐状态缺失: " + it.getKey());
			}
		}
	}

	private void normalize(DashboardLayoutDTO layout) {
		layout.setVersion(1);
		layout.setScope("GLOBAL");
		layout.setUserConfigurable(false);
		if (layout.getItems() != null) {
			// 去掉白名单外的残留项，保证旧值升级后仍可用
			layout.getItems()
				.removeIf(it -> it == null || !WIDGET_KEYS.contains(it.getKey()) || it.getSpan() == null
						|| !ALLOWED_SPANS.contains(it.getSpan()));
		}
	}

	private DashboardLayoutDTO withSource(DashboardLayoutDTO layout, String source) {
		layout.setSource(source);
		layout.setScope("GLOBAL");
		layout.setUserConfigurable(false);
		return layout;
	}

	private List<DashboardSummaryDTO.DailyCountDTO> buildUserTrend() {
		LocalDateTime start = LocalDate.now().minusDays(6).atStartOfDay();
		List<User> users = userMapper
			.selectList(new LambdaQueryWrapper<User>().ge(User::getCreateTime, start).select(User::getCreateTime));
		Map<LocalDate, Long> grouped = users.stream()
			.filter(u -> u.getCreateTime() != null)
			.collect(Collectors.groupingBy(u -> u.getCreateTime().toLocalDate(), Collectors.counting()));
		List<DashboardSummaryDTO.DailyCountDTO> trend = new ArrayList<>(7);
		for (int i = 6; i >= 0; i--) {
			LocalDate day = LocalDate.now().minusDays(i);
			DashboardSummaryDTO.DailyCountDTO point = new DashboardSummaryDTO.DailyCountDTO();
			point.setDate(day.toString());
			point.setCount(grouped.getOrDefault(day, 0L));
			trend.add(point);
		}
		return trend;
	}

}
