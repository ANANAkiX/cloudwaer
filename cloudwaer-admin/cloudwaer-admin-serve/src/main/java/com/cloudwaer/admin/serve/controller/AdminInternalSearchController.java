package com.cloudwaer.admin.serve.controller;

import com.cloudwaer.admin.serve.search.AdminModuleSearchProvider;
import com.cloudwaer.common.core.annotation.PermissionCode;
import com.cloudwaer.common.core.result.Result;
import com.cloudwaer.search.api.dto.ExportRequestDTO;
import com.cloudwaer.search.api.dto.ModuleSearchRequestDTO;
import com.cloudwaer.search.api.dto.ModuleSearchResultDTO;
import com.cloudwaer.search.api.dto.SearchHitDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * admin 内部检索接口（供全局检索聚合调用）。
 *
 * @author cloudwaer
 */
@RestController
@RequestMapping("/admin/internal")
@RequiredArgsConstructor
@Tag(name = "Admin 内部检索", description = "仅全局检索服务调用")
public class AdminInternalSearchController {

	private final AdminModuleSearchProvider adminModuleSearchProvider;

	@PostMapping("/search")
	@PermissionCode(value = "admin:internal:search", enable = false)
	@Operation(summary = "模块内检索", description = "X-Internal-Call 内部调用")
	public Result<ModuleSearchResultDTO> search(@RequestBody ModuleSearchRequestDTO request) {
		return Result.success(adminModuleSearchProvider.search(request));
	}

	@PostMapping("/search/export")
	@PermissionCode(value = "admin:internal:search", enable = false)
	@Operation(summary = "检索源全量导出", description = "X-Internal-Call 内部调用，ES 同步用")
	public Result<List<SearchHitDTO>> export(@RequestBody ExportRequestDTO request) {
		return Result
			.success(adminModuleSearchProvider.export(request.getSourceKey(), request.getOffset(), request.getLimit()));
	}

}
