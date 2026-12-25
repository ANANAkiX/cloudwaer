package com.cloudwaer.search.serve.service.impl;

import com.cloudwaer.common.core.util.SecurityContextUtil;
import com.cloudwaer.search.api.dto.GlobalSearchResultDTO;
import com.cloudwaer.search.api.dto.ModuleSearchRequestDTO;
import com.cloudwaer.search.api.dto.ModuleSearchResultDTO;
import com.cloudwaer.search.api.dto.SearchFieldDTO;
import com.cloudwaer.search.api.dto.SearchHitDTO;
import com.cloudwaer.search.api.dto.SearchSourceDTO;
import com.cloudwaer.search.api.spi.ModuleSearchProvider;
import com.cloudwaer.search.serve.client.RemoteSearchClient;
import com.cloudwaer.search.serve.config.SearchProperties;
import com.cloudwaer.search.serve.es.GlobalSearchEsClient;
import com.cloudwaer.search.serve.service.GlobalSearchService;
import com.cloudwaer.search.serve.service.SearchSourceService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 全局检索聚合：读配置 → engine 分流（es / 模块 fan-out）→ 行级权限过滤 → 按 type 分组。
 *
 * <p>
 * 模块 fan-out 优先本地 Bean（单体）；微服务下无本地 Bean 时经 RemoteSearchClient 调各模块 internal 接口。 engine=es
 * 的检索源优先查 ES（定时同步的索引），ES 异常自动回退模块 fan-out。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
@Service
public class GlobalSearchServiceImpl implements GlobalSearchService {

	private final SearchSourceService searchSourceService;

	private final SearchProperties searchProperties;

	private final List<ModuleSearchProvider> providers;

	private final RemoteSearchClient remoteSearchClient;

	private final GlobalSearchEsClient esClient;

	private final ExecutorService executor = Executors.newFixedThreadPool(8, r -> {
		Thread t = new Thread(r, "search-agg");
		t.setDaemon(true);
		return t;
	});

	public GlobalSearchServiceImpl(SearchSourceService searchSourceService, SearchProperties searchProperties,
			ObjectProvider<ModuleSearchProvider> providerProvider, RemoteSearchClient remoteSearchClient,
			GlobalSearchEsClient esClient) {
		this.searchSourceService = searchSourceService;
		this.searchProperties = searchProperties;
		this.providers = providerProvider.orderedStream().collect(Collectors.toList());
		this.remoteSearchClient = remoteSearchClient;
		this.esClient = esClient;
	}

	@Override
	public GlobalSearchResultDTO search(String keyword, String modules, String sourceKeys, String types,
			Integer limit) {
		long start = System.currentTimeMillis();
		GlobalSearchResultDTO result = new GlobalSearchResultDTO();
		String kw = keyword == null ? "" : keyword.trim();
		result.setKeyword(kw);
		if (kw.length() < searchProperties.getMinKeywordLength()
				|| kw.length() > searchProperties.getMaxKeywordLength()) {
			result.setCostMs(System.currentTimeMillis() - start);
			return result;
		}

		int groupLimit = limit != null && limit > 0 ? Math.min(limit, 20) : searchProperties.getGroupLimit();
		Set<String> moduleFilter = splitToSet(modules);
		Set<String> sourceFilter = splitToSet(sourceKeys);
		Set<String> typeFilter = splitToSet(types);
		List<String> userPerms = SecurityContextUtil.getCurrentPermissions();
		String userId = SecurityContextUtil.getCurrentUserId() == null ? null
				: String.valueOf(SecurityContextUtil.getCurrentUserId());
		boolean seeAll = userPerms != null && userPerms.contains("admin:permission:view");

		List<SearchSourceDTO> sources = searchSourceService.listEnabled().stream().filter(s -> {
			if (!moduleFilter.isEmpty() && !moduleFilter.contains(s.getModule())) {
				return false;
			}
			if (!sourceFilter.isEmpty() && !sourceFilter.contains(s.getSourceKey())) {
				return false;
			}
			if (!typeFilter.isEmpty() && !typeFilter.contains(s.getSourceType())) {
				return false;
			}
			if (StringUtils.hasText(s.getPermissionCode()) && !seeAll
					&& (userPerms == null || !userPerms.contains(s.getPermissionCode()))) {
				return false;
			}
			return true;
		}).collect(Collectors.toList());

		if (sources.isEmpty()) {
			result.setCostMs(System.currentTimeMillis() - start);
			return result;
		}

		List<SearchHitDTO> all = new ArrayList<>();

		// ---- engine=es 分组：优先 ES，异常回退模块 fan-out ----
		List<SearchSourceDTO> esSources = sources.stream()
			.filter(s -> "es".equalsIgnoreCase(s.getEngine()) && searchProperties.getEs().isQueryEnabled())
			.collect(Collectors.toList());
		List<SearchSourceDTO> moduleSources = sources.stream()
			.filter(s -> !esSources.contains(s))
			.collect(Collectors.toList());
		if (!esSources.isEmpty()) {
			try {
				List<String> esKeys = esSources.stream()
					.map(SearchSourceDTO::getSourceKey)
					.collect(Collectors.toList());
				all.addAll(esClient.search(esKeys, kw, groupLimit * Math.max(1, esKeys.size())));
			}
			catch (Exception e) {
				log.warn("es search failed, fallback to module fan-out: {}", e.getMessage());
				moduleSources.addAll(esSources);
			}
		}

		// ---- 模块 fan-out：本地 Bean 优先，否则跨服务 HTTP ----
		if (!moduleSources.isEmpty()) {
			Map<String, List<SearchSourceDTO>> byModule = moduleSources.stream()
				.collect(Collectors.groupingBy(SearchSourceDTO::getModule, LinkedHashMap::new, Collectors.toList()));
			Map<String, ModuleSearchProvider> providerMap = providers.stream()
				.collect(Collectors.toMap(ModuleSearchProvider::getModule, p -> p, (a, b) -> a));

			List<CompletableFuture<List<SearchHitDTO>>> futures = new ArrayList<>();
			for (Map.Entry<String, List<SearchSourceDTO>> entry : byModule.entrySet()) {
				String module = entry.getKey();
				ModuleSearchProvider local = providerMap.get(module);
				List<SearchSourceDTO> moduleSourceList = entry.getValue();
				ModuleSearchRequestDTO req = buildRequest(kw, moduleSourceList, groupLimit);
				futures.add(CompletableFuture.supplyAsync(() -> {
					long t0 = System.currentTimeMillis();
					try {
						ModuleSearchResultDTO r;
						if (local != null) {
							r = local.search(req);
						}
						else {
							r = remoteSearchClient.search(module, moduleSourceList, req);
						}
						return r == null || r.getHits() == null ? List.<SearchHitDTO>of() : r.getHits();
					}
					catch (Exception e) {
						log.warn("module search failed: {} - {}", module, e.getMessage());
						return List.<SearchHitDTO>of();
					}
				}, executor));
			}
			for (CompletableFuture<List<SearchHitDTO>> future : futures) {
				try {
					all.addAll(future.get(searchProperties.getModuleTimeoutMs(), TimeUnit.MILLISECONDS));
				}
				catch (TimeoutException te) {
					future.cancel(true);
					log.warn("module search timeout");
				}
				catch (Exception e) {
					log.warn("module search join error: {}", e.getMessage());
				}
			}
		}

		// ---- 行级权限过滤（fan-out 内已滤过；对 ES 命中补齐同样规则，标记字段缺失时放行）----
		// 同时剔除无路由命中：前端点击直接 return，展示只会造成「点了没反应」
		List<SearchHitDTO> visible = all.stream()
			.filter(h -> StringUtils.hasText(h.getRoute()))
			.filter(h -> isHitVisible(h, userPerms, userId, seeAll))
			.collect(Collectors.toList());

		result.setTotal(visible.size());
		for (SearchHitDTO hit : visible) {
			String type = hit.getSourceType() == null ? "detail" : hit.getSourceType();
			switch (type) {
				case "action" -> result.getActions().add(hit);
				case "list" -> result.getLists().add(hit);
				default -> result.getDetails().add(hit);
			}
		}
		sortAndTrim(result.getActions(), groupLimit);
		sortAndTrim(result.getLists(), groupLimit);
		sortAndTrim(result.getDetails(), groupLimit);
		result.setCostMs(System.currentTimeMillis() - start);
		return result;
	}

	/**
	 * 行级可见性（与各模块 Provider 的过滤规则保持一致；extra 缺少标记字段视为模块侧已过滤，直接放行）。
	 */
	private boolean isHitVisible(SearchHitDTO hit, List<String> userPerms, String userId, boolean seeAllAdmin) {
		Map<String, Object> extra = hit.getExtra();
		if (extra == null) {
			return true;
		}
		String sourceKey = hit.getSourceKey();
		if ("admin.permission".equals(sourceKey) && extra.get("permissionCode") instanceof String code) {
			return seeAllAdmin || (userPerms != null && userPerms.contains(code));
		}
		if ("wiki.doc".equals(sourceKey) && extra.containsKey("publicRead")) {
			boolean seeAll = hasAny(userPerms, "wiki:doc:view", "wiki:doc", "wiki:doc:edit", "wiki:doc:add");
			if (seeAll) {
				return true;
			}
			if (Integer.valueOf(1).equals(toInt(extra.get("publicRead")))) {
				return true;
			}
			return userId != null && userId.equals(String.valueOf(extra.get("authorId")));
		}
		if ("wiki.space".equals(sourceKey) && extra.containsKey("publicRead")) {
			boolean seeAll = hasAny(userPerms, "wiki:space:view", "wiki:space");
			return seeAll || Integer.valueOf(1).equals(toInt(extra.get("publicRead")));
		}
		if ("blog.article".equals(sourceKey) && extra.containsKey("publishStatus")) {
			boolean seeAll = hasAny(userPerms, "blog:article:view", "blog:article", "blog:article:edit",
					"blog:article:add", "blog:article:delete");
			return seeAll || Integer.valueOf(1).equals(toInt(extra.get("publishStatus")));
		}
		return true;
	}

	private static Integer toInt(Object value) {
		if (value == null) {
			return null;
		}
		if (value instanceof Number n) {
			return n.intValue();
		}
		try {
			return Integer.parseInt(String.valueOf(value));
		}
		catch (NumberFormatException e) {
			return null;
		}
	}

	private static boolean hasAny(List<String> perms, String... codes) {
		if (perms == null || perms.isEmpty()) {
			return false;
		}
		for (String code : codes) {
			if (perms.contains(code)) {
				return true;
			}
		}
		return false;
	}

	private ModuleSearchRequestDTO buildRequest(String keyword, List<SearchSourceDTO> sources, int limit) {
		ModuleSearchRequestDTO req = new ModuleSearchRequestDTO();
		req.setKeyword(keyword);
		req.setUserId(SecurityContextUtil.getCurrentUserId());
		req.setUsername(SecurityContextUtil.getCurrentUsername());
		// 必须在请求线程读取；supplyAsync 线程无 RequestContextHolder
		req.setPermissions(SecurityContextUtil.getCurrentPermissions());
		req.setLimit(limit);
		req.setSourceKeys(sources.stream().map(SearchSourceDTO::getSourceKey).collect(Collectors.toList()));
		req.setTypes(sources.stream().map(SearchSourceDTO::getSourceType).distinct().collect(Collectors.toList()));

		Set<String> fieldKeys = new LinkedHashSet<>();
		Map<String, String> modes = new LinkedHashMap<>();
		Map<String, Integer> boosts = new LinkedHashMap<>();
		for (SearchSourceDTO s : sources) {
			if (s.getFields() == null) {
				continue;
			}
			for (SearchFieldDTO f : s.getFields()) {
				if (f.getEnabled() == null || f.getEnabled() != 1) {
					continue;
				}
				fieldKeys.add(f.getFieldKey());
				if (StringUtils.hasText(f.getMatchMode())) {
					modes.put(f.getFieldKey(), f.getMatchMode());
				}
				if (f.getBoost() != null) {
					boosts.put(f.getFieldKey(), f.getBoost());
				}
			}
		}
		req.setFieldKeys(new ArrayList<>(fieldKeys));
		req.setMatchModes(modes);
		req.setBoosts(boosts);
		return req;
	}

	private void sortAndTrim(List<SearchHitDTO> list, int limit) {
		list.sort((a, b) -> Double.compare(b.getScore() == null ? 0 : b.getScore(),
				a.getScore() == null ? 0 : a.getScore()));
		if (list.size() > limit) {
			list.subList(limit, list.size()).clear();
		}
	}

	private Set<String> splitToSet(String csv) {
		if (!StringUtils.hasText(csv)) {
			return Collections.emptySet();
		}
		return Arrays.stream(csv.split(","))
			.map(String::trim)
			.filter(StringUtils::hasText)
			.collect(Collectors.toCollection(LinkedHashSet::new));
	}

}
