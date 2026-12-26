package com.cloudwaer.sentinel.manage;

import com.alibaba.csp.sentinel.dashboard.client.SentinelApiClient;
import com.alibaba.csp.sentinel.dashboard.datasource.entity.rule.ParamFlowRuleEntity;
import com.alibaba.csp.sentinel.dashboard.discovery.AppManagement;
import com.alibaba.csp.sentinel.dashboard.discovery.MachineInfo;
import com.alibaba.csp.sentinel.dashboard.repository.rule.RuleRepository;
import com.alibaba.csp.sentinel.util.StringUtil;
import com.cloudwaer.common.core.annotation.PermissionCode;
import com.cloudwaer.common.core.result.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Sentinel 热点参数规则管理
 */
@RestController
@RequestMapping("/sentinel/rule/hotspot")
public class SentinelHotspotRuleController {

	@Autowired
	private RuleRepository<ParamFlowRuleEntity, Long> repository;

	@Autowired
	private AppManagement appManagement;

	@Autowired
	private SentinelApiClient sentinelApiClient;

	@Autowired
	private RulePersistenceService persistence;

	@GetMapping("/list")
	@PermissionCode("sentinel:hotspot:list")
	public Result<List<ParamFlowRuleEntity>> list(@RequestParam String app, @RequestParam String ip,
			@RequestParam Integer port) {
		if (StringUtil.isEmpty(app) || StringUtil.isEmpty(ip) || port == null) {
			return Result.fail("app/ip/port 不能为空");
		}
		if (!appManagement.isValidMachineOfApp(app, ip)) {
			return Result.fail("given ip does not belong to given app");
		}
		try {
			// 只读客户端，不回写仓库（saveAll 是全局清空语义，会误删其他应用的规则）
			List<ParamFlowRuleEntity> rules = sentinelApiClient.fetchParamFlowRulesOfMachine(app, ip, port)
				.get(5000, TimeUnit.MILLISECONDS);
			if (rules == null || rules.isEmpty()) {
				persistence.restoreToMachine(app, ip, port);
				rules = sentinelApiClient.fetchParamFlowRulesOfMachine(app, ip, port).get(5000, TimeUnit.MILLISECONDS);
			}
			return Result.success(rules);
		}
		catch (Throwable t) {
			return Result.fail(t.getMessage());
		}
	}

	@PostMapping("/add")
	@PermissionCode("sentinel:hotspot:add")
	public Result<ParamFlowRuleEntity> add(@RequestBody ParamFlowRuleEntity entity) {
		String err = validate(entity);
		if (err != null) {
			return Result.fail(err);
		}
		entity.setId(null);
		Date date = new Date();
		entity.setGmtCreate(date);
		entity.setGmtModified(date);
		try {
			entity = repository.save(entity);
			persistence.persistHotspot(entity.getApp());
			publishRules(entity.getApp(), entity.getIp(), entity.getPort());
			return Result.success(entity);
		}
		catch (Throwable t) {
			return Result.fail(t.getMessage());
		}
	}

	@PostMapping("/update")
	@PermissionCode("sentinel:hotspot:edit")
	public Result<ParamFlowRuleEntity> update(@RequestBody ParamFlowRuleEntity entity) {
		if (entity.getId() == null) {
			return Result.fail("id 不能为空");
		}
		ParamFlowRuleEntity old = repository.findById(entity.getId());
		if (old == null) {
			return Result.fail("规则不存在");
		}
		String err = validate(entity);
		if (err != null) {
			return Result.fail(err);
		}
		entity.setGmtCreate(old.getGmtCreate());
		entity.setGmtModified(new Date());
		try {
			ParamFlowRuleEntity saved = repository.save(entity);
			persistence.persistHotspot(saved.getApp());
			publishRules(saved.getApp(), saved.getIp(), saved.getPort());
			return Result.success(saved);
		}
		catch (Throwable t) {
			return Result.fail(t.getMessage());
		}
	}

	@DeleteMapping("/delete")
	@PermissionCode("sentinel:hotspot:delete")
	public Result<Long> delete(@RequestParam Long id) {
		if (id == null) {
			return Result.fail("id 不能为空");
		}
		ParamFlowRuleEntity old = repository.findById(id);
		if (old == null) {
			return Result.success(id);
		}
		try {
			repository.delete(id);
			persistence.persistHotspotAfterDelete(old.getApp());
			publishRules(old.getApp(), old.getIp(), old.getPort());
			return Result.success(id);
		}
		catch (Throwable t) {
			return Result.fail(t.getMessage());
		}
	}

	private void publishRules(String app, String ip, Integer port) throws Exception {
		List<ParamFlowRuleEntity> rules = repository.findAllByMachine(MachineInfo.of(app, ip, port));
		sentinelApiClient.setParamFlowRuleOfMachine(app, ip, port, rules).get(5000, TimeUnit.MILLISECONDS);
	}

	private String validate(ParamFlowRuleEntity e) {
		if (StringUtil.isBlank(e.getApp()) || StringUtil.isBlank(e.getIp()) || e.getPort() == null) {
			return "app/ip/port 不能为空";
		}
		if (!appManagement.isValidMachineOfApp(e.getApp(), e.getIp())) {
			return "given ip does not belong to given app";
		}
		if (e.getRule() == null) {
			return "rule 不能为空";
		}
		if (StringUtil.isBlank(e.getResource())) {
			return "resource 不能为空";
		}
		if (e.getParamIdx() == null || e.getParamIdx() < 0) {
			return "paramIdx（参数索引）必须大于等于 0";
		}
		if (e.getCount() < 0) {
			return "count 必须大于等于 0";
		}
		if (e.getDurationInSec() <= 0) {
			e.getRule().setDurationInSec(1L);
		}
		return null;
	}

}
