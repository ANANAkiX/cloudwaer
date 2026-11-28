package com.cloudwaer.search.serve.controller;

import com.cloudwaer.common.core.annotation.PermissionCode;
import com.cloudwaer.common.core.annotation.RequireLogin;
import com.cloudwaer.common.core.result.Result;
import com.cloudwaer.search.api.dto.SearchModuleOptionDTO;
import com.cloudwaer.search.api.dto.SearchSourceDTO;
import com.cloudwaer.search.api.dto.SearchSourceSaveDTO;
import com.cloudwaer.search.serve.service.SearchSourceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 检索源配置管理。
 *
 * @author cloudwaer
 */
@RestController
@RequestMapping("/search")
@RequiredArgsConstructor
@Tag(name = "检索配置", description = "检索源与字段开关")
public class SearchSourceController {

	private final SearchSourceService searchSourceService;

	/**
	 * @ 提及模块列表（登录即可，供全局搜索框使用）。
	 */
	@GetMapping("/modules")
	@RequireLogin
	@Operation(summary = "可检索模块列表", description = "输入 @ 时下拉；仅启用中的 source 所属模块")
	public Result<List<SearchModuleOptionDTO>> modules() {
		return Result.success(searchSourceService.listEnabledModules());
	}

	@GetMapping("/source/list")
	@PermissionCode("search:source:view")
	@Operation(summary = "检索源列表")
	public Result<List<SearchSourceDTO>> list(@RequestParam(value = "module", required = false) String module) {
		if (module != null && !module.isBlank()) {
			return Result.success(searchSourceService.listByModule(module));
		}
		return Result.success(searchSourceService.listAll());
	}

	@PostMapping("/source/save")
	@PermissionCode("search:source:save")
	@Operation(summary = "保存检索源与字段")
	public Result<Boolean> save(@RequestBody SearchSourceSaveDTO dto) {
		return Result.success(searchSourceService.save(dto));
	}

	@PostMapping("/source/toggle")
	@PermissionCode("search:source:save")
	@Operation(summary = "启用/停用检索源")
	public Result<Boolean> toggle(@RequestParam("sourceKey") String sourceKey,
			@RequestParam("enabled") Integer enabled) {
		return Result.success(searchSourceService.toggle(sourceKey, enabled));
	}

}
