package com.cloudwaer.admin.serve.controller;

import com.cloudwaer.admin.serve.dto.DashboardLayoutDTO;
import com.cloudwaer.admin.serve.dto.DashboardSummaryDTO;
import com.cloudwaer.admin.serve.service.DashboardService;
import com.cloudwaer.common.core.annotation.PermissionCode;
import com.cloudwaer.common.core.annotation.RequireLogin;
import com.cloudwaer.common.core.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 首页数据大屏：布局（服务器设置 dashboard.layout）+ 平台统计。
 *
 * <p>
 * 布局 scope 预留 USER：后续扩展 sys_user 用户级配置后，前端切换 scope 即可，无需改本接口契约。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
@RestController
@RequestMapping("/admin/dashboard")
@Tag(name = "首页数据大屏", description = "布局读写（全局默认，存服务器设置）与平台统计聚合")
public class DashboardController {

	@Autowired
	private DashboardService dashboardService;

	@GetMapping("/layout")
	@RequireLogin
	@Operation(summary = "读取大屏布局", description = "返回全局默认布局（sys_setting: dashboard.layout），未保存时为代码默认")
	public Result<DashboardLayoutDTO> layout() {
		return Result.success(dashboardService.getLayout());
	}

	@PutMapping("/layout")
	@PermissionCode("admin:setting:publish")
	@Operation(summary = "保存大屏布局", description = "写入服务器设置并立即发布为全局默认（保存即生效）")
	public Result<Boolean> saveLayout(@RequestBody DashboardLayoutDTO layout) {
		dashboardService.saveLayout(layout);
		return Result.success(true);
	}

	@PostMapping("/layout/reset")
	@PermissionCode("admin:setting:reset")
	@Operation(summary = "恢复默认布局", description = "清空已保存布局，回落代码默认并立即发布")
	public Result<Boolean> resetLayout() {
		dashboardService.resetLayout();
		return Result.success(true);
	}

	@GetMapping("/summary")
	@RequireLogin
	@Operation(summary = "平台统计", description = "在线会话、用户总数与 7 日趋势、网关路由、未读站内信")
	public Result<DashboardSummaryDTO> summary() {
		return Result.success(dashboardService.summary());
	}

}
