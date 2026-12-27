package com.cloudwaer.sentinel.manage;

import com.alibaba.cloud.nacos.NacosConfigManager;
import com.alibaba.csp.sentinel.dashboard.client.SentinelApiClient;
import com.alibaba.csp.sentinel.dashboard.datasource.entity.rule.DegradeRuleEntity;
import com.alibaba.csp.sentinel.dashboard.datasource.entity.rule.FlowRuleEntity;
import com.alibaba.csp.sentinel.dashboard.datasource.entity.rule.ParamFlowRuleEntity;
import com.alibaba.csp.sentinel.dashboard.repository.rule.InMemoryRuleRepositoryAdapter;
import com.alibaba.csp.sentinel.dashboard.repository.rule.RuleRepository;
import com.cloudwaer.common.core.util.RedisUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Sentinel 规则持久化（规则落地）。
 * <p>
 * 规则默认存 dashboard 内存，重启即丢。本组件在规则变更时把「应用级全量规则」做镜像： 微服务（有 NacosConfigManager）落 Nacos
 * dataId（sentinel-rules-{type}-{app}）； <b>单体无 Nacos 时自动降级落 Redis</b>（key 前缀
 * cloudwaer:sentinel:，不过期）——规则落地不依赖 Nacos。
 * 启动时回放进内存仓库；客户端机器心跳首次上线时把该应用的规则补推过去（应对客户端/控制台双双重启的场景）。
 */
@Component
public class RulePersistenceService {

	private static final Logger logger = LoggerFactory.getLogger(RulePersistenceService.class);

	private static final String GROUP = "SENTINEL_RULES";

	private static final String INDEX_DATA_ID = "sentinel-rules-index";

	@Autowired(required = false)
	private NacosConfigManager nacosConfigManager;

	/** 单体降级：无 Nacos 时规则镜像落 Redis（规则落地不依赖 Nacos） */
	@Autowired(required = false)
	private RedisUtil redisUtil;

	@Autowired
	private InMemoryRuleRepositoryAdapter<FlowRuleEntity> flowRepository;

	@Autowired
	private RuleRepository<DegradeRuleEntity, Long> degradeRepository;

	@Autowired
	private RuleRepository<ParamFlowRuleEntity, Long> hotspotRepository;

	@Autowired
	private SentinelApiClient sentinelApiClient;

	private final ObjectMapper objectMapper = new ObjectMapper();

	/** 本进程内已完成补推的机器，避免每次心跳重复推送 */
	private final Set<String> pushedMachines = java.util.Collections.synchronizedSet(new LinkedHashSet<>());

	// ===== 变更持久化（管理 API 调用） =====

	public void persistFlow(String app) {
		persist("flow", app, flowRepository.findAllByApp(app), false);
	}

	public void persistDegrade(String app) {
		persist("degrade", app, degradeRepository.findAllByApp(app), false);
	}

	public void persistHotspot(String app) {
		persist("hotspot", app, hotspotRepository.findAllByApp(app), false);
	}

	/** 删除最后一条规则时允许把配置清空（防误清保护只对非删除路径生效） */
	public void persistFlowAfterDelete(String app) {
		persist("flow", app, flowRepository.findAllByApp(app), true);
	}

	public void persistDegradeAfterDelete(String app) {
		persist("degrade", app, degradeRepository.findAllByApp(app), true);
	}

	public void persistHotspotAfterDelete(String app) {
		persist("hotspot", app, hotspotRepository.findAllByApp(app), true);
	}

	// ===== 启动回放（在 Tomcat 接受请求前完成，避免心跳抢跑） =====

	@jakarta.annotation.PostConstruct
	public void init() {
		restoreAll();
	}

	public void restoreAll() {
		if (!storageAvailable()) {
			logger.warn("Nacos/Redis 均不可用，跳过 Sentinel 规则回放");
			return;
		}
		try {
			List<String> entries = readIndex();
			for (String entry : entries) {
				int idx = entry.indexOf(':');
				if (idx <= 0) {
					continue;
				}
				String type = entry.substring(0, idx);
				String app = entry.substring(idx + 1);
				restoreOne(type, app);
			}
			logger.info("Sentinel 规则回放完成: entries={}", entries);
		}
		catch (Exception e) {
			logger.error("Sentinel 规则回放失败", e);
		}
	}

	private void restoreOne(String type, String app) throws Exception {
		String json = readConfig(dataId(type, app));
		if (json == null || json.isBlank()) {
			return;
		}
		// 注意：不能用 saveAll（上游实现是全局 clear 再保存，会把其他应用的规则清掉），逐条 save 合并
		switch (type) {
			case "flow" -> {
				for (FlowRuleEntity e : objectMapper.readValue(json, new TypeReference<List<FlowRuleEntity>>() {
				})) {
					flowRepository.save(e);
				}
			}
			case "degrade" -> {
				for (DegradeRuleEntity e : objectMapper.readValue(json, new TypeReference<List<DegradeRuleEntity>>() {
				})) {
					degradeRepository.save(e);
				}
			}
			case "hotspot" -> {
				for (ParamFlowRuleEntity e : objectMapper.readValue(json,
						new TypeReference<List<ParamFlowRuleEntity>>() {
						})) {
					hotspotRepository.save(e);
				}
			}
			default -> logger.warn("未知规则类型: {}", type);
		}
		logger.info("规则回放: type={}, app={}", type, app);
	}

	// ===== 机器上线补推 =====

	public void onMachineOnline(String app, String ip, int port) {
		String key = app + "|" + ip + "|" + port;
		if (pushedMachines.contains(key)) {
			return;
		}
		pushedMachines.add(key);
		restoreToMachine(app, ip, port);
	}

	/**
	 * 把应用级规则重绑到当前机器并推送。
	 * <p>
	 * 规则持久化时绑定了当时的 ip:port；机器 IP 漂移（DHCP）或传输端口自增后，
	 * 按机器匹配会找不到规则导致补推为空——这里统一重绑自愈（心跳与空列表查询共用）。
	 */
	public void restoreToMachine(String app, String ip, int port) {
		try {
			boolean rebound = false;

			List<FlowRuleEntity> flows = flowRepository.findAllByApp(app);
			for (FlowRuleEntity e : flows) {
				if (!ip.equals(e.getIp()) || !Integer.valueOf(port).equals(e.getPort())) {
					e.setIp(ip);
					e.setPort(port);
					flowRepository.save(e);
					rebound = true;
				}
			}
			if (rebound) {
				persistFlow(app);
			}
			if (!flows.isEmpty()) {
				sentinelApiClient.setFlowRuleOfMachineAsync(app, ip, port, flows);
			}

			List<DegradeRuleEntity> degrades = degradeRepository.findAllByApp(app);
			boolean dRebound = false;
			for (DegradeRuleEntity e : degrades) {
				if (!ip.equals(e.getIp()) || !Integer.valueOf(port).equals(e.getPort())) {
					e.setIp(ip);
					e.setPort(port);
					degradeRepository.save(e);
					dRebound = true;
				}
			}
			if (dRebound) {
				persistDegrade(app);
			}
			if (!degrades.isEmpty()) {
				sentinelApiClient.setDegradeRuleOfMachine(app, ip, port, degrades);
			}

			List<ParamFlowRuleEntity> hotspots = hotspotRepository.findAllByApp(app);
			boolean hRebound = false;
			for (ParamFlowRuleEntity e : hotspots) {
				if (!ip.equals(e.getIp()) || !Integer.valueOf(port).equals(e.getPort())) {
					e.setIp(ip);
					e.setPort(port);
					hotspotRepository.save(e);
					hRebound = true;
				}
			}
			if (hRebound) {
				persistHotspot(app);
			}
			if (!hotspots.isEmpty()) {
				sentinelApiClient.setParamFlowRuleOfMachine(app, ip, port, hotspots);
			}

			if (!flows.isEmpty() || !degrades.isEmpty() || !hotspots.isEmpty()) {
				logger.info("机器规则重绑并补推: app={}, machine={}:{}, flow={}, degrade={}, hotspot={}, rebound={}", app, ip,
						port, flows.size(), degrades.size(), hotspots.size(), rebound);
			}
		}
		catch (Exception e) {
			logger.warn("机器规则补推失败: {}:{} -> {}", ip, port, e.getMessage());
		}
	}

	// ===== 内部 =====

	private String dataId(String type, String app) {
		return "sentinel-rules-" + type + "-" + app;
	}

	// ===== 存储后端：微服务走 Nacos；单体（无 NacosConfigManager）降级走 Redis =====

	private static final String REDIS_KEY_PREFIX = "cloudwaer:sentinel:";

	private boolean redisAvailable() {
		return redisUtil != null && redisUtil.isAvailable();
	}

	/** 是否有可用的持久化后端 */
	private boolean storageAvailable() {
		return nacosConfigManager != null || redisAvailable();
	}

	private String storeName() {
		return nacosConfigManager != null ? "Nacos" : "Redis";
	}

	/** 读规则镜像：优先 Nacos，单体读 Redis */
	private String readConfig(String dataId) throws Exception {
		if (nacosConfigManager != null) {
			return nacosConfigManager.getConfigService().getConfig(dataId, GROUP, 3000);
		}
		if (redisAvailable()) {
			return redisUtil.get(REDIS_KEY_PREFIX + dataId);
		}
		return null;
	}

	/** 写规则镜像：优先 Nacos，单体写 Redis（不过期，重启可回放） */
	private boolean writeConfig(String dataId, String json) throws Exception {
		if (nacosConfigManager != null) {
			return nacosConfigManager.getConfigService().publishConfig(dataId, GROUP, json);
		}
		if (redisAvailable()) {
			return redisUtil.set(REDIS_KEY_PREFIX + dataId, json);
		}
		return false;
	}

	private void persist(String type, String app, List<?> rules, boolean allowEmpty) {
		if (!storageAvailable()) {
			logger.warn("Nacos/Redis 均不可用，规则未持久化: type={}, app={}", type, app);
			return;
		}
		try {
			boolean empty = rules == null || rules.isEmpty();
			if (empty && !allowEmpty) {
				// 防误清：仓库为空但存储已有数据时拒绝覆盖（多实例/回放不全时的保护）
				String existing = readConfig(dataId(type, app));
				if (existing != null && !existing.isBlank() && !existing.trim().equals("[]")) {
					logger.warn("跳过空规则持久化（保护已有配置）: type={}, app={}", type, app);
					return;
				}
			}
			String json = objectMapper.writeValueAsString(empty ? new ArrayList<>() : rules);
			boolean ok = writeConfig(dataId(type, app), json);
			updateIndex(type + ":" + app);
			logger.info("规则持久化到{}: type={}, app={}, count={}, ok={}", storeName(), type, app,
					rules == null ? 0 : rules.size(), ok);
		}
		catch (Exception e) {
			logger.error("规则持久化失败: type={}, app={}", type, app, e);
		}
	}

	private List<String> readIndex() throws Exception {
		String json = readConfig(INDEX_DATA_ID);
		if (json == null || json.isBlank()) {
			return new ArrayList<>();
		}
		return objectMapper.readValue(json, new TypeReference<List<String>>() {
		});
	}

	private void updateIndex(String entry) throws Exception {
		List<String> entries = readIndex();
		if (entries.contains(entry)) {
			return;
		}
		entries.add(entry);
		writeConfig(INDEX_DATA_ID, objectMapper.writeValueAsString(entries));
	}

}
