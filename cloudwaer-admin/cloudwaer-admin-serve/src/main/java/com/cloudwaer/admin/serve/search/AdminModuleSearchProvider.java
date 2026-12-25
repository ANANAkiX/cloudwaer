package com.cloudwaer.admin.serve.search;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cloudwaer.admin.serve.entity.Permission;
import com.cloudwaer.admin.serve.mapper.PermissionMapper;
import com.cloudwaer.search.api.dto.ModuleSearchRequestDTO;
import com.cloudwaer.search.api.dto.ModuleSearchResultDTO;
import com.cloudwaer.search.api.dto.SearchHitDTO;
import com.cloudwaer.search.api.spi.ModuleSearchProvider;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * admin 模块全局检索提供方（打样：sys_permission 权限码/名称）。
 *
 * @author cloudwaer
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminModuleSearchProvider implements ModuleSearchProvider {

	public static final String MODULE = "admin";

	public static final String SOURCE_PERMISSION = "admin.permission";

	/** 页面型权限（有独立路由） */
	private static final int TYPE_PAGE = 2;

	/** 操作型按钮（无路由，应跳父页面） */
	private static final int TYPE_BUTTON = 3;

	private final PermissionMapper permissionMapper;

	@Override
	public String getModule() {
		return MODULE;
	}

	@Override
	public ModuleSearchResultDTO search(ModuleSearchRequestDTO request) {
		long start = System.currentTimeMillis();
		ModuleSearchResultDTO result = new ModuleSearchResultDTO();
		result.setModule(MODULE);
		result.setHits(new ArrayList<>());

		String keyword = request.getKeyword() == null ? "" : request.getKeyword().trim();
		if (!StringUtils.hasText(keyword)) {
			result.setTookMs(System.currentTimeMillis() - start);
			return result;
		}
		List<String> sourceKeys = request.getSourceKeys();
		if (sourceKeys != null && !sourceKeys.isEmpty() && !sourceKeys.contains(SOURCE_PERMISSION)) {
			result.setTookMs(System.currentTimeMillis() - start);
			return result;
		}

		List<String> fieldKeys = request.getFieldKeys() == null || request.getFieldKeys().isEmpty()
				? List.of("permissionName", "permissionCode") : request.getFieldKeys();
		Map<String, Integer> boosts = request.getBoosts() == null ? Map.of() : request.getBoosts();

		List<Permission> permissions = queryPermissions(keyword, fieldKeys, Math.max(request.getLimit() * 3, 30));
		// 「权限码」等口语词在 name/code 中往往无字面命中，回退到「权限」
		if (permissions.isEmpty() && keyword.contains("权限码")) {
			permissions = queryPermissions("权限", fieldKeys, Math.max(request.getLimit() * 3, 30));
		}
		if (permissions.isEmpty()) {
			result.setTookMs(System.currentTimeMillis() - start);
			return result;
		}

		Map<Long, Permission> byId = loadParents(permissions);

		// 权限上下文：优先请求线程传入的 permissions（异步线程无 RequestContextHolder）
		List<String> userPerms = request.getPermissions();
		boolean seeAll = userPerms != null && userPerms.contains("admin:permission:view");

		int baseBoostName = boosts.getOrDefault("permissionName", 20);
		int baseBoostCode = boosts.getOrDefault("permissionCode", 30);

		List<SearchHitDTO> hits = new ArrayList<>();
		for (Permission p : permissions) {
			if (p.getPermissionCode() == null) {
				continue;
			}
			// 无菜单权限查看时，仅返回用户已拥有的权限码
			if (!seeAll && (userPerms == null || !userPerms.contains(p.getPermissionCode()))) {
				continue;
			}
			String route = resolveRoute(p, byId);
			// 无法解析到可跳转路由的目录节点直接跳过，避免误跳
			if (!StringUtils.hasText(route)) {
				continue;
			}

			SearchHitDTO hit = new SearchHitDTO();
			hit.setId(String.valueOf(p.getId()));
			hit.setSourceKey(SOURCE_PERMISSION);
			hit.setModule(MODULE);
			// 页面 → list；按钮 → action（前端分组）
			Integer type = p.getPermissionType();
			if (type != null && type == TYPE_PAGE) {
				hit.setSourceType("list");
			}
			else {
				hit.setSourceType("action");
			}
			hit.setTitle(p.getPermissionName());
			String snippet = p.getPermissionCode();
			if (StringUtils.hasText(p.getDescription())) {
				snippet = snippet + " — " + p.getDescription();
			}
			hit.setSnippet(snippet);
			hit.setRoute(route);
			hit.setIcon(p.getIcon());

			double score = 0.5;
			if (StringUtils.hasText(p.getPermissionCode())
					&& p.getPermissionCode().toLowerCase().contains(keyword.toLowerCase())) {
				score = Math.min(1.0, baseBoostCode / 30.0);
			}
			else if (StringUtils.hasText(p.getPermissionName())
					&& p.getPermissionName().toLowerCase().contains(keyword.toLowerCase())) {
				score = Math.min(1.0, baseBoostName / 30.0);
			}
			else if (keyword.contains("权限码")) {
				score = 0.6;
			}
			// 页面级结果略优先，避免按钮项把真正入口挤掉
			if (type != null && type == TYPE_PAGE) {
				score = Math.min(1.0, score + 0.15);
			}
			hit.setScore(score);

			Map<String, Object> extra = new LinkedHashMap<>();
			extra.put("permissionCode", p.getPermissionCode());
			extra.put("permissionType", p.getPermissionType());
			hit.setExtra(extra);
			hits.add(hit);
		}

		hits.sort((a, b) -> Double.compare(b.getScore() == null ? 0 : b.getScore(),
				a.getScore() == null ? 0 : a.getScore()));
		int limit = Math.max(1, request.getLimit());
		if (hits.size() > limit) {
			hits = new ArrayList<>(hits.subList(0, limit));
		}
		result.setHits(hits);
		result.setTookMs(System.currentTimeMillis() - start);
		return result;
	}

	/**
	 * 导出全量权限命中（ES 同步用）：不按用户权限过滤，查询侧再做行级过滤。
	 */
	@Override
	public List<SearchHitDTO> export(String sourceKey, int offset, int limit) {
		if (!SOURCE_PERMISSION.equals(sourceKey)) {
			return List.of();
		}
		LambdaQueryWrapper<Permission> wrapper = new LambdaQueryWrapper<>();
		wrapper.isNotNull(Permission::getPermissionCode)
			.orderByAsc(Permission::getId)
			.last("LIMIT " + Math.max(1, limit) + " OFFSET " + Math.max(0, offset));
		List<SearchHitDTO> hits = new ArrayList<>();
		Map<Long, Permission> byId = loadParents(permissionMapper.selectList(wrapper));
		for (Permission p : permissionMapper.selectList(wrapper)) {
			if (p.getPermissionCode() == null) {
				continue;
			}
			String route = resolveRoute(p, byId);
			// 与 search() 一致：无法跳转的目录节点不导出，避免 ES 出现点不动的命中
			if (!StringUtils.hasText(route)) {
				continue;
			}
			SearchHitDTO hit = new SearchHitDTO();
			hit.setId(String.valueOf(p.getId()));
			hit.setSourceKey(SOURCE_PERMISSION);
			hit.setModule(MODULE);
			Integer type = p.getPermissionType();
			hit.setSourceType(type != null && type == TYPE_PAGE ? "list" : "action");
			hit.setTitle(p.getPermissionName());
			String snippet = p.getPermissionCode();
			if (StringUtils.hasText(p.getDescription())) {
				snippet = snippet + " — " + p.getDescription();
			}
			hit.setSnippet(snippet);
			hit.setRoute(route);
			hit.setIcon(p.getIcon());
			hit.setScore(0.5);
			Map<String, Object> extra = new LinkedHashMap<>();
			extra.put("permissionCode", p.getPermissionCode());
			extra.put("permissionType", p.getPermissionType());
			hit.setExtra(extra);
			hit.setContent(p.getPermissionName() + " " + p.getPermissionCode() + " "
					+ (p.getDescription() == null ? "" : p.getDescription()));
			hits.add(hit);
		}
		return hits;
	}

	/**
	 * 解析可跳转路由：自身 route_path → 沿父链找最近有路由的页面。 目录且无子路由时返回 null（不瞎跳菜单管理）。
	 */
	private String resolveRoute(Permission p, Map<Long, Permission> byId) {
		Permission cur = p;
		int depth = 0;
		while (cur != null && depth < 6) {
			if (StringUtils.hasText(cur.getRoutePath())) {
				return normalizeRoute(cur.getRoutePath());
			}
			if (cur.getParentId() == null) {
				break;
			}
			cur = byId.get(cur.getParentId());
			depth++;
		}
		return null;
	}

	private String normalizeRoute(String routePath) {
		String r = routePath.trim();
		if (!r.startsWith("/")) {
			r = "/" + r;
		}
		// 去掉多余尾斜杠（根路径除外）
		if (r.length() > 1 && r.endsWith("/")) {
			r = r.substring(0, r.length() - 1);
		}
		return r;
	}

	/** 批量加载父链，供 resolveRoute 使用 */
	private Map<Long, Permission> loadParents(List<Permission> roots) {
		Map<Long, Permission> byId = new HashMap<>();
		List<Long> pending = roots.stream()
			.map(Permission::getId)
			.filter(Objects::nonNull)
			.collect(Collectors.toList());
		int guard = 0;
		while (!pending.isEmpty() && guard < 5) {
			List<Permission> batch = permissionMapper.selectBatchIds(pending);
			if (batch.isEmpty()) {
				break;
			}
			pending = new ArrayList<>();
			for (Permission item : batch) {
				if (item.getId() != null && !byId.containsKey(item.getId())) {
					byId.put(item.getId(), item);
					if (item.getParentId() != null && !byId.containsKey(item.getParentId())) {
						pending.add(item.getParentId());
					}
				}
			}
			guard++;
		}
		return byId;
	}

	private List<Permission> queryPermissions(String keyword, List<String> fieldKeys, int limit) {
		LambdaQueryWrapper<Permission> wrapper = new LambdaQueryWrapper<>();
		wrapper.and(w -> {
			boolean first = true;
			for (String field : fieldKeys) {
				switch (field) {
					case "permissionName" -> {
						if (!first) {
							w.or();
						}
						w.like(Permission::getPermissionName, keyword);
						first = false;
					}
					case "permissionCode" -> {
						if (!first) {
							w.or();
						}
						w.like(Permission::getPermissionCode, keyword);
						first = false;
					}
					case "description" -> {
						if (!first) {
							w.or();
						}
						w.like(Permission::getDescription, keyword);
						first = false;
					}
					default -> {
						// 未知字段忽略
					}
				}
			}
			if (first) {
				w.like(Permission::getPermissionName, keyword);
			}
		});
		// 排除纯目录（type=1）且自身无路由的噪音，有路由的目录仍可命中
		wrapper.last("LIMIT " + Math.max(1, limit));
		return permissionMapper.selectList(wrapper);
	}

}
