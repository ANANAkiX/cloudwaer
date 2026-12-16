package com.cloudwaer.sentinel.manage;

import com.alibaba.csp.sentinel.dashboard.datasource.entity.MetricEntity;
import com.alibaba.csp.sentinel.dashboard.domain.vo.MetricVo;
import com.alibaba.csp.sentinel.dashboard.repository.metric.MetricsRepository;
import com.alibaba.csp.sentinel.util.StringUtil;
import com.cloudwaer.common.core.annotation.PermissionCode;
import com.cloudwaer.common.core.result.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Sentinel 实时监控（QPS / RT）
 */
@RestController
@RequestMapping("/sentinel/metric")
public class SentinelMetricController {

	private static final long MAX_QUERY_INTERVAL_MS = 1000L * 60 * 60;

	@Autowired
	private MetricsRepository<MetricEntity> metricStore;

	@GetMapping("/top")
	@PermissionCode("sentinel:metric:list")
	public Result<Map<String, Object>> top(@RequestParam String app, @RequestParam(required = false) Integer pageIndex,
			@RequestParam(required = false) Integer pageSize, @RequestParam(required = false) Boolean desc,
			@RequestParam(required = false) Long startTime, @RequestParam(required = false) Long endTime,
			@RequestParam(required = false) String searchKey) {
		if (StringUtil.isEmpty(app)) {
			return Result.fail("app 不能为空");
		}
		if (pageIndex == null || pageIndex <= 0) {
			pageIndex = 1;
		}
		if (pageSize == null) {
			pageSize = 6;
		}
		if (pageSize >= 20) {
			pageSize = 20;
		}
		if (desc == null) {
			desc = true;
		}
		long end = endTime != null ? endTime : System.currentTimeMillis();
		long start = startTime != null ? startTime : end - 1000L * 60 * 5;
		if (end - start > MAX_QUERY_INTERVAL_MS) {
			return Result.fail("时间跨度不能超过 1 小时");
		}
		List<String> resources = metricStore.listResourcesOfApp(app);
		if (resources == null || resources.isEmpty()) {
			return Result.success(null);
		}
		if (!desc) {
			Collections.reverse(resources);
		}
		if (StringUtil.isNotEmpty(searchKey)) {
			List<String> searched = new ArrayList<>();
			for (String resource : resources) {
				if (resource.contains(searchKey)) {
					searched.add(resource);
				}
			}
			resources = searched;
		}
		int totalPage = (resources.size() + pageSize - 1) / pageSize;
		List<String> topResource = new ArrayList<>();
		if (pageIndex <= totalPage) {
			topResource = resources.subList((pageIndex - 1) * pageSize,
					Math.min(pageIndex * pageSize, resources.size()));
		}
		Map<String, Iterable<MetricVo>> metric = new LinkedHashMap<>();
		for (String resource : topResource) {
			List<MetricEntity> entities = metricStore.queryByAppAndResourceBetween(app, resource, start, end);
			List<MetricVo> vos = MetricVo.fromMetricEntities(entities, resource);
			metric.put(resource, sortAndDistinct(vos));
		}
		Map<String, Object> resultMap = new HashMap<>(8);
		resultMap.put("totalCount", resources.size());
		resultMap.put("totalPage", totalPage);
		resultMap.put("pageIndex", pageIndex);
		resultMap.put("pageSize", pageSize);
		resultMap.put("metric", metric);
		return Result.success(resultMap);
	}

	@GetMapping("/resource")
	@PermissionCode("sentinel:metric:list")
	public Result<Iterable<MetricVo>> resource(@RequestParam String app, @RequestParam String identity,
			@RequestParam(required = false) Long startTime, @RequestParam(required = false) Long endTime) {
		if (StringUtil.isEmpty(app) || StringUtil.isEmpty(identity)) {
			return Result.fail("app/identity 不能为空");
		}
		long end = endTime != null ? endTime : System.currentTimeMillis();
		long start = startTime != null ? startTime : end - 1000L * 60;
		if (end - start > MAX_QUERY_INTERVAL_MS) {
			return Result.fail("时间跨度不能超过 1 小时");
		}
		List<MetricEntity> entities = metricStore.queryByAppAndResourceBetween(app, identity, start, end);
		List<MetricVo> vos = MetricVo.fromMetricEntities(entities, identity);
		return Result.success(sortAndDistinct(vos));
	}

	private Iterable<MetricVo> sortAndDistinct(List<MetricVo> vos) {
		if (vos == null) {
			return null;
		}
		Map<Long, MetricVo> map = new TreeMap<>();
		for (MetricVo vo : vos) {
			MetricVo oldVo = map.get(vo.getTimestamp());
			if (oldVo == null || vo.getGmtCreate() > oldVo.getGmtCreate()) {
				map.put(vo.getTimestamp(), vo);
			}
		}
		return map.values();
	}

}
