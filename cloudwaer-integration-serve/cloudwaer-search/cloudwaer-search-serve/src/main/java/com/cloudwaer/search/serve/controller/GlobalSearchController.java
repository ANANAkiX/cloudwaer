package com.cloudwaer.search.serve.controller;

import com.cloudwaer.common.core.annotation.RequireLogin;
import com.cloudwaer.common.core.result.Result;
import com.cloudwaer.search.api.dto.GlobalSearchResultDTO;
import com.cloudwaer.search.serve.service.GlobalSearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 全局检索入口（登录即可，无独立权限码）。
 *
 * @author cloudwaer
 */
@RestController
@RequestMapping("/search")
@RequiredArgsConstructor
@Tag(name = "全局检索", description = "顶栏全局搜索聚合")
public class GlobalSearchController {

	private final GlobalSearchService globalSearchService;

	@GetMapping("/global")
	@RequireLogin
	@Operation(summary = "全局搜索", description = "按关键词聚合各模块命中，分 action/list/detail 返回")
	public Result<GlobalSearchResultDTO> global(@RequestParam("keyword") String keyword,
			@RequestParam(value = "modules", required = false) String modules,
			@RequestParam(value = "sourceKeys", required = false) String sourceKeys,
			@RequestParam(value = "types", required = false) String types,
			@RequestParam(value = "limit", required = false) Integer limit) {
		return Result.success(globalSearchService.search(keyword, modules, sourceKeys, types, limit));
	}

}
