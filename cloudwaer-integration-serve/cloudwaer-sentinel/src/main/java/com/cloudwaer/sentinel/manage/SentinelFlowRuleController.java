package com.cloudwaer.sentinel.manage;

import com.alibaba.csp.sentinel.dashboard.client.SentinelApiClient;
import com.alibaba.csp.sentinel.dashboard.datasource.entity.rule.FlowRuleEntity;
import com.alibaba.csp.sentinel.dashboard.discovery.AppManagement;
import com.alibaba.csp.sentinel.dashboard.discovery.MachineInfo;
import com.alibaba.csp.sentinel.dashboard.repository.rule.InMemoryRuleRepositoryAdapter;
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
 * Sentinel 流控规则管理（限流）
 */
@RestController
@RequestMapping("/sentinel/rule/flow")
public class SentinelFlowRuleController {

	@Autowired
	private InMemoryRuleRepositoryAdapter<FlowRuleEntity> repository;

	@Autowired
	private AppManagement appManagement;

	@Autowired
	private SentinelApiClient sentinelApiClient;

	@Autowired
	private RulePersistenceService persistence;

	@GetMapping("/list")
	@PermissionCode("sentinel:flow:list")
	public Result<List<FlowRuleEntity>> list(@RequestParam String app, @RequestParam String ip,
			@RequestParam Integer port) {
		if (StringUtil.isEmpty(app) || StringUtil.isEmpty(ip) || port == null) {
			return Result.fail("app/ip/port 不能为空");
		}
		if (!appManagement.isValidMachineOfApp(app, ip)) {
			return Result.fail("given ip does not belong to given app");
		}
		try {
			// 只读客户端，不回写仓库（saveAll 是全局清空语义，会误删其他应用的规则）
			List<FlowRuleEntity> rules = sentinelApiClient.fetchFlowRuleOfMachine(app, ip, port);
			if (rules == null || rules.isEmpty()) {
				// 客户端为空：可能是机器 IP/端口漂移后未补推，重绑并补推后重取
				persistence.restoreToMachine(app, ip, port);
				rules = sentinelApiClient.fetchFlowRuleOfMachine(app, ip, port);
			}
			return Result.success(rules);
		}
		catch (Throwable t) {
			return Result.fail(t.getMessage());
		}
	}

	@PostMapping("/add")
	@PermissionCode("sentinel:flow:add")
	public Result<FlowRuleEntity> add(@RequestBody FlowRuleEntity entity) {
		String err = validate(entity);
		if (err != null) {
			return Result.fail(err);
		}
		entity.setId(null);
		Date date = new Date();
		entity.setGmtCreate(date);
		entity.setGmtModified(date);
		entity.setLimitApp(entity.getLimitApp().trim());
		entity.setResource(entity.getResource().trim());
		try {
			entity = repository.save(entity);
			persistence.persistFlow(entity.getApp());
			publishRules(entity.getApp(), entity.getIp(), entity.getPort());
			return Result.success(entity);
		}
		catch (Throwable t) {
			return Result.fail(t.getMessage());
		}
	}

	@PostMapping("/update")
	@PermissionCode("sentinel:flow:edit")
	public Result<FlowRuleEntity> update(@RequestBody FlowRuleEntity entity) {
		if (entity.getId() == null) {
			return Result.fail("id 不能为空");
		}
		FlowRuleEntity old = repository.findById(entity.getId());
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
			FlowRuleEntity saved = repository.save(entity);
			persistence.persistFlow(saved.getApp());
			publishRules(saved.getApp(), saved.getIp(), saved.getPort());
			return Result.success(saved);
		}
		catch (Throwable t) {
			return Result.fail(t.getMessage());
		}
	}

	@DeleteMapping("/delete")
	@PermissionCode("sentinel:flow:delete")
	public Result<Long> delete(@RequestParam Long id) {
		if (id == null) {
			return Result.fail("id 不能为空");
		}
		FlowRuleEntity old = repository.findById(id);
		if (old == null) {
			return Result.success(id);
		}
		try {
			repository.delete(id);
			persistence.persistFlowAfterDelete(old.getApp());
			publishRules(old.getApp(), old.getIp(), old.getPort());
			return Result.success(id);
		}
		catch (Throwable t) {
			return Result.fail(t.getMessage());
		}
	}

	private void publishRules(String app, String ip, Integer port) throws Exception {
		List<FlowRuleEntity> rules = repository.findAllByMachine(MachineInfo.of(app, ip, port));
		sentinelApiClient.setFlowRuleOfMachineAsync(app, ip, port, rules).get(5000, TimeUnit.MILLISECONDS);
	}

	private String validate(FlowRuleEntity e) {
		if (StringUtil.isBlank(e.getApp()) || StringUtil.isBlank(e.getIp()) || e.getPort() == null) {
			return "app/ip/port 不能为空";
		}
		if (!appManagement.isValidMachineOfApp(e.getApp(), e.getIp())) {
			return "given ip does not belong to given app";
		}
		if (StringUtil.isBlank(e.getResource())) {
			return "resource 不能为空";
		}
		if (StringUtil.isBlank(e.getLimitApp())) {
			e.setLimitApp("default");
		}
		if (e.getGrade() == null || (e.getGrade() != 0 && e.getGrade() != 1)) {
			return "grade 必须为 0（线程数）或 1（QPS）";
		}
		if (e.getCount() == null || e.getCount() < 0) {
			return "count 必须大于等于 0";
		}
		if (e.getStrategy() == null) {
			e.setStrategy(0);
		}
		if (e.getStrategy() != 0 && StringUtil.isBlank(e.getRefResource())) {
			return "关联/链路模式下 refResource 不能为空";
		}
		if (e.getControlBehavior() == null) {
			e.setControlBehavior(0);
		}
		if (e.getControlBehavior() == 1 && e.getWarmUpPeriodSec() == null) {
			return "warmUpPeriodSec 不能为空（Warm Up 模式）";
		}
		if (e.getControlBehavior() == 2 && e.getMaxQueueingTimeMs() == null) {
			return "maxQueueingTimeMs 不能为空（排队模式）";
		}
		return null;
	}

}
