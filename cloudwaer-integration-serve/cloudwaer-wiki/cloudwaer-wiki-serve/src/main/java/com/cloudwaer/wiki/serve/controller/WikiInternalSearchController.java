package com.cloudwaer.wiki.serve.controller;

import com.cloudwaer.common.core.annotation.PermissionCode;
import com.cloudwaer.common.core.result.Result;
import com.cloudwaer.search.api.dto.ExportRequestDTO;
import com.cloudwaer.search.api.dto.ModuleSearchRequestDTO;
import com.cloudwaer.search.api.dto.ModuleSearchResultDTO;
import com.cloudwaer.search.api.dto.SearchHitDTO;
import com.cloudwaer.wiki.serve.search.WikiModuleSearchProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * wiki 内部检索接口（供全局检索聚合与 ES 同步调用）。
 *
 * @author cloudwaer
 */
@RestController
@RequestMapping("/wiki/internal")
@RequiredArgsConstructor
@Tag(name = "Wiki 内部检索", description = "仅全局检索服务调用")
public class WikiInternalSearchController {

	private final WikiModuleSearchProvider wikiModuleSearchProvider;

	@PostMapping("/search")
	@PermissionCode(value = "wiki:internal:search", enable = false)
	@Operation(summary = "模块内检索", description = "X-Internal-Call 内部调用")
	public Result<ModuleSearchResultDTO> search(@RequestBody ModuleSearchRequestDTO request) {
		return Result.success(wikiModuleSearchProvider.search(request));
	}

	@PostMapping("/search/export")
	@PermissionCode(value = "wiki:internal:search", enable = false)
	@Operation(summary = "检索源全量导出", description = "X-Internal-Call 内部调用，ES 同步用")
	public Result<List<SearchHitDTO>> export(@RequestBody ExportRequestDTO request) {
		return Result
			.success(wikiModuleSearchProvider.export(request.getSourceKey(), request.getOffset(), request.getLimit()));
	}

}
