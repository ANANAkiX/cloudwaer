package com.cloudwaer.sentinel.manage;

import com.alibaba.csp.sentinel.dashboard.datasource.entity.MetricEntity;
import com.alibaba.csp.sentinel.dashboard.datasource.entity.rule.DegradeRuleEntity;
import com.alibaba.csp.sentinel.dashboard.datasource.entity.rule.FlowRuleEntity;
import com.alibaba.csp.sentinel.dashboard.discovery.AppInfo;
import com.alibaba.csp.sentinel.dashboard.discovery.AppManagement;
import com.alibaba.csp.sentinel.dashboard.domain.vo.MetricVo;
import com.alibaba.csp.sentinel.dashboard.repository.metric.MetricsRepository;
import com.alibaba.csp.sentinel.dashboard.repository.rule.InMemoryRuleRepositoryAdapter;
import com.cloudwaer.common.core.annotation.RequireLogin;
import com.cloudwaer.common.core.result.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 首页数据大屏·Sentinel 统计：应用/机器/规则计数 + 近 5 分钟 QPS/RT 趋势。
 *
 * <p>
 * 本模块无 lombok / swagger 依赖，DTO 用普通 POJO。
 * </p>
 *
 * @author cloudwaer
 */
@RestController
@RequestMapping("/sentinel/dashboard")
public class SentinelDashboardController {

	private static final long TREND_WINDOW_MS = 5 * 60 * 1000L;

	private static final int MAX_TREND_RESOURCES = 5;

	@Autowired
	private AppManagement appManagement;

	@Autowired
	private InMemoryRuleRepositoryAdapter<FlowRuleEntity> flowRepository;

	@Autowired
	private InMemoryRuleRepositoryAdapter<DegradeRuleEntity> degradeRepository;

	@Autowired
	private MetricsRepository<MetricEntity> metricStore;

	@GetMapping("/summary")
	@RequireLogin
	public Result<SentinelDashboardDTO> summary() {
		SentinelDashboardDTO dto = new SentinelDashboardDTO();
		List<String> apps = appManagement.getAppNames();
		int appCount = apps == null ? 0 : apps.size();
		dto.setAppCount(appCount);

		int machineCount = 0;
		int flowCount = 0;
		int degradeCount = 0;
		String metricApp = null;
		if (apps != null) {
			for (String app : apps) {
				AppInfo info = appManagement.getDetailApp(app);
				if (info != null && info.getMachines() != null) {
					machineCount += info.getMachines().size();
				}
				flowCount += safeSize(flowRepository.findAllByApp(app));
				degradeCount += safeSize(degradeRepository.findAllByApp(app));
				if (metricApp == null && info != null && info.getMachines() != null && !info.getMachines().isEmpty()) {
					metricApp = app;
				}
			}
		}
		dto.setMachineCount(machineCount);
		dto.setFlowRuleCount(flowCount);
		dto.setDegradeRuleCount(degradeCount);
		dto.setQpsPoints(buildTrend(metricApp));
		return Result.success(dto);
	}

	/**
	 * 近 5 分钟资源聚合趋势（前 N 个资源按时间戳合并 passQps / max rt）
	 */
	private List<QpsPointDTO> buildTrend(String app) {
		List<QpsPointDTO> points = new ArrayList<>();
		if (app == null) {
			return points;
		}
		List<String> resources = metricStore.listResourcesOfApp(app);
		if (resources == null || resources.isEmpty()) {
			return points;
		}
		long end = System.currentTimeMillis();
		long start = end - TREND_WINDOW_MS;
		Map<Long, double[]> agg = new TreeMap<>();
		int picked = 0;
		for (String resource : resources) {
			if (picked >= MAX_TREND_RESOURCES) {
				break;
			}
			picked++;
			List<MetricEntity> entities = metricStore.queryByAppAndResourceBetween(app, resource, start, end);
			if (entities == null || entities.isEmpty()) {
				continue;
			}
			for (MetricVo vo : MetricVo.fromMetricEntities(entities, resource)) {
				if (vo == null || vo.getTimestamp() == null) {
					continue;
				}
				double[] bucket = agg.computeIfAbsent(vo.getTimestamp(), k -> new double[2]);
				bucket[0] += vo.getPassQps() == null ? 0 : vo.getPassQps();
				bucket[1] = Math.max(bucket[1], vo.getRt() == null ? 0 : vo.getRt());
			}
		}
		for (Map.Entry<Long, double[]> e : agg.entrySet()) {
			QpsPointDTO p = new QpsPointDTO();
			p.setTimestamp(e.getKey());
			p.setQps(e.getValue()[0]);
			p.setRt(e.getValue()[1]);
			points.add(p);
		}
		return points;
	}

	private static int safeSize(List<?> list) {
		return list == null ? 0 : list.size();
	}

	/**
	 * 大屏统计响应
	 */
	public static class SentinelDashboardDTO {

		private int appCount;

		private int machineCount;

		private int flowRuleCount;

		private int degradeRuleCount;

		private List<QpsPointDTO> qpsPoints;

		public int getAppCount() {
			return appCount;
		}

		public void setAppCount(int appCount) {
			this.appCount = appCount;
		}

		public int getMachineCount() {
			return machineCount;
		}

		public void setMachineCount(int machineCount) {
			this.machineCount = machineCount;
		}

		public int getFlowRuleCount() {
			return flowRuleCount;
		}

		public void setFlowRuleCount(int flowRuleCount) {
			this.flowRuleCount = flowRuleCount;
		}

		public int getDegradeRuleCount() {
			return degradeRuleCount;
		}

		public void setDegradeRuleCount(int degradeRuleCount) {
			this.degradeRuleCount = degradeRuleCount;
		}

		public List<QpsPointDTO> getQpsPoints() {
			return qpsPoints;
		}

		public void setQpsPoints(List<QpsPointDTO> qpsPoints) {
			this.qpsPoints = qpsPoints;
		}

	}

	/**
	 * 趋势点
	 */
	public static class QpsPointDTO {

		private Long timestamp;

		private Double qps;

		private Double rt;

		public Long getTimestamp() {
			return timestamp;
		}

		public void setTimestamp(Long timestamp) {
			this.timestamp = timestamp;
		}

		public Double getQps() {
			return qps;
		}

		public void setQps(Double qps) {
			this.qps = qps;
		}

		public Double getRt() {
			return rt;
		}

		public void setRt(Double rt) {
			this.rt = rt;
		}

	}

}
