package com.cloudwaer.search.serve.service.impl;

import com.cloudwaer.common.core.util.SecurityContextUtil;
import com.cloudwaer.search.api.dto.GlobalSearchResultDTO;
import com.cloudwaer.search.api.dto.ModuleSearchRequestDTO;
import com.cloudwaer.search.api.dto.ModuleSearchResultDTO;
import com.cloudwaer.search.api.dto.SearchFieldDTO;
import com.cloudwaer.search.api.dto.SearchHitDTO;
import com.cloudwaer.search.api.dto.SearchSourceDTO;
import com.cloudwaer.search.api.spi.ModuleSearchProvider;
import com.cloudwaer.search.serve.config.SearchProperties;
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
 * 全局检索聚合：读配置 → 按模块 fan-out → 按 type 分组。
 *
 * @author cloudwaer
 */
@Slf4j
@Service
public class GlobalSearchServiceImpl implements GlobalSearchService {

	private final SearchSourceService searchSourceService;

	private final SearchProperties searchProperties;

	private final List<ModuleSearchProvider> providers;

	private final ExecutorService executor = Executors.newFixedThreadPool(8, r -> {
		Thread t = new Thread(r, "search-agg");
		t.setDaemon(true);
		return t;
	});

	public GlobalSearchServiceImpl(SearchSourceService searchSourceService, SearchProperties searchProperties,
			ObjectProvider<ModuleSearchProvider> providerProvider) {
		this.searchSourceService = searchSourceService;
		this.searchProperties = searchProperties;
		this.providers = providerProvider.orderedStream().collect(Collectors.toList());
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

		if (sources.isEmpty() || providers.isEmpty()) {
			log.debug("global search skip: sources={}, providers={}", sources.size(), providers.size());
			result.setCostMs(System.currentTimeMillis() - start);
			return result;
		}

		// 按 module 分组请求
		Map<String, List<SearchSourceDTO>> byModule = sources.stream()
			.collect(Collectors.groupingBy(SearchSourceDTO::getModule, LinkedHashMap::new, Collectors.toList()));

		Map<String, ModuleSearchProvider> providerMap = providers.stream()
			.collect(Collectors.toMap(ModuleSearchProvider::getModule, p -> p, (a, b) -> a));

		List<CompletableFuture<ModuleSearchResultDTO>> futures = new ArrayList<>();
		for (Map.Entry<String, List<SearchSourceDTO>> entry : byModule.entrySet()) {
			ModuleSearchProvider provider = providerMap.get(entry.getKey());
			if (provider == null) {
				log.debug("no ModuleSearchProvider for module={}", entry.getKey());
				continue;
			}
			ModuleSearchRequestDTO req = buildRequest(kw, entry.getValue(), groupLimit);
			futures.add(CompletableFuture.supplyAsync(() -> {
				long t0 = System.currentTimeMillis();
				try {
					ModuleSearchResultDTO r = provider.search(req);
					if (r != null && r.getTookMs() <= 0) {
						r.setTookMs(System.currentTimeMillis() - t0);
					}
					return r;
				}
				catch (Exception e) {
					log.warn("module search failed: {} - {}", entry.getKey(), e.getMessage());
					ModuleSearchResultDTO empty = new ModuleSearchResultDTO();
					empty.setModule(entry.getKey());
					empty.setTookMs(System.currentTimeMillis() - t0);
					return empty;
				}
			}, executor));
		}

		List<SearchHitDTO> all = new ArrayList<>();
		for (CompletableFuture<ModuleSearchResultDTO> future : futures) {
			try {
				ModuleSearchResultDTO r = future.get(searchProperties.getModuleTimeoutMs(), TimeUnit.MILLISECONDS);
				if (r != null && r.getHits() != null) {
					all.addAll(r.getHits());
				}
			}
			catch (TimeoutException te) {
				future.cancel(true);
				log.warn("module search timeout");
			}
			catch (Exception e) {
				log.warn("module search join error: {}", e.getMessage());
			}
		}

		result.setTotal(all.size());
		for (SearchHitDTO hit : all) {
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
