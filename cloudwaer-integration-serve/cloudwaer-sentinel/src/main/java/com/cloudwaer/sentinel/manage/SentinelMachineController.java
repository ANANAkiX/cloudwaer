package com.cloudwaer.sentinel.manage;

import com.alibaba.csp.sentinel.dashboard.discovery.AppInfo;
import com.alibaba.csp.sentinel.dashboard.discovery.AppManagement;
import com.alibaba.csp.sentinel.dashboard.discovery.MachineInfo;
import com.cloudwaer.common.core.annotation.PermissionCode;
import com.cloudwaer.common.core.result.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Sentinel 应用/机器管理（Cloudwaer 管理端风格 API）
 */
@RestController
@RequestMapping("/sentinel/machine")
public class SentinelMachineController {

	@Autowired
	private AppManagement appManagement;

	@GetMapping("/apps")
	@PermissionCode("sentinel:machine:list")
	public Result<List<String>> apps() {
		return Result.success(appManagement.getAppNames());
	}

	@GetMapping("/list")
	@PermissionCode("sentinel:machine:list")
	public Result<AppInfo> list(@RequestParam String app) {
		return Result.success(appManagement.getDetailApp(app));
	}

	@DeleteMapping("/remove")
	@PermissionCode("sentinel:machine:remove")
	public Result<Boolean> remove(@RequestParam String app, @RequestParam String ip, @RequestParam Integer port) {
		return Result.success(appManagement.removeMachine(app, ip, port));
	}

	@GetMapping("/brief")
	@PermissionCode("sentinel:machine:list")
	public Result<java.util.Set<AppInfo>> brief() {
		return Result.success(appManagement.getBriefApps());
	}

}
