package com.cloudwaer.job.serve.controller;

import com.cloudwaer.common.core.annotation.PermissionCode;
import com.cloudwaer.common.core.result.Result;
import com.cloudwaer.job.api.dto.OnceJobDTO;
import com.cloudwaer.job.serve.service.OnceJobService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 一次性任务内部接口（仅供其它服务调用：{@code @PermissionCode(enable=false)} + {@code X-Internal-Call}）。
 *
 * @author cloudwaer
 */
@RestController
@RequestMapping("/internal/once")
public class JobOnceInternalController {

	private final OnceJobService onceJobService;

	public JobOnceInternalController(OnceJobService onceJobService) {
		this.onceJobService = onceJobService;
	}

	@PostMapping("/upsert")
	@PermissionCode(value = "job:info:save", enable = false)
	public Result<Boolean> upsert(@RequestBody OnceJobDTO job) {
		return Result.success(onceJobService.upsert(job));
	}

	@PostMapping("/disable")
	@PermissionCode(value = "job:info:update", enable = false)
	public Result<Boolean> disable(@RequestParam("bizKey") String bizKey) {
		return Result.success(onceJobService.disable(bizKey));
	}

	@PostMapping("/remove")
	@PermissionCode(value = "job:info:remove", enable = false)
	public Result<Boolean> remove(@RequestParam("bizKey") String bizKey) {
		return Result.success(onceJobService.remove(bizKey));
	}

}
