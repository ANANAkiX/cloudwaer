package com.cloudwaer.sentinel.manage;

import com.alibaba.csp.sentinel.dashboard.client.SentinelApiClient;
import com.alibaba.csp.sentinel.dashboard.datasource.entity.rule.DegradeRuleEntity;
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

/**
 * Sentinel 降级规则管理（熔断）
 */
@RestController
@RequestMapping("/sentinel/rule/degrade")
public class SentinelDegradeRuleController {

	@Autowired
	private RuleRepository<DegradeRuleEntity, Long> repository;

	@Autowired
	private AppManagement appManagement;

	@Autowired
	private SentinelApiClient sentinelApiClient;

	@Autowired
	private RulePersistenceService persistence;

	@GetMapping("/list")
	@PermissionCode("sentinel:degrade:list")
	public Result<List<DegradeRuleEntity>> list(@RequestParam String app, @RequestParam String ip,
			@RequestParam Integer port) {
		if (StringUtil.isEmpty(app) || StringUtil.isEmpty(ip) || port == null) {
			return Result.fail("app/ip/port 不能为空");
		}
		if (!appManagement.isValidMachineOfApp(app, ip)) {
			return Result.fail("given ip does not belong to given app");
		}
		try {
			// 只读客户端，不回写仓库（saveAll 是全局清空语义，会误删其他应用的规则）
			List<DegradeRuleEntity> rules = sentinelApiClient.fetchDegradeRuleOfMachine(app, ip, port);
			if (rules == null || rules.isEmpty()) {
				persistence.restoreToMachine(app, ip, port);
				rules = sentinelApiClient.fetchDegradeRuleOfMachine(app, ip, port);
			}
			return Result.success(rules);
		}
		catch (Throwable t) {
			return Result.fail(t.getMessage());
		}
	}

	@PostMapping("/add")
	@PermissionCode("sentinel:degrade:add")
	public Result<DegradeRuleEntity> add(@RequestBody DegradeRuleEntity entity) {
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
			persistence.persistDegrade(entity.getApp());
			publishRules(entity.getApp(), entity.getIp(), entity.getPort());
			return Result.success(entity);
		}
		catch (Throwable t) {
			return Result.fail(t.getMessage());
		}
	}

	@PostMapping("/update")
	@PermissionCode("sentinel:degrade:edit")
	public Result<DegradeRuleEntity> update(@RequestBody DegradeRuleEntity entity) {
		if (entity.getId() == null) {
			return Result.fail("id 不能为空");
		}
		DegradeRuleEntity old = repository.findById(entity.getId());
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
			DegradeRuleEntity saved = repository.save(entity);
			persistence.persistDegrade(saved.getApp());
			publishRules(saved.getApp(), saved.getIp(), saved.getPort());
			return Result.success(saved);
		}
		catch (Throwable t) {
			return Result.fail(t.getMessage());
		}
	}

	@DeleteMapping("/delete")
	@PermissionCode("sentinel:degrade:delete")
	public Result<Long> delete(@RequestParam Long id) {
		if (id == null) {
			return Result.fail("id 不能为空");
		}
		DegradeRuleEntity old = repository.findById(id);
		if (old == null) {
			return Result.success(id);
		}
		try {
			repository.delete(id);
			persistence.persistDegradeAfterDelete(old.getApp());
			publishRules(old.getApp(), old.getIp(), old.getPort());
			return Result.success(id);
		}
		catch (Throwable t) {
			return Result.fail(t.getMessage());
		}
	}

	private void publishRules(String app, String ip, Integer port) throws Exception {
		List<DegradeRuleEntity> rules = repository.findAllByMachine(MachineInfo.of(app, ip, port));
		sentinelApiClient.setDegradeRuleOfMachine(app, ip, port, rules);
	}

	private String validate(DegradeRuleEntity e) {
		if (StringUtil.isBlank(e.getApp()) || StringUtil.isBlank(e.getIp()) || e.getPort() == null) {
			return "app/ip/port 不能为空";
		}
		if (!appManagement.isValidMachineOfApp(e.getApp(), e.getIp())) {
			return "given ip does not belong to given app";
		}
		if (StringUtil.isBlank(e.getResource())) {
			return "resource 不能为空";
		}
		if (e.getGrade() == null || e.getGrade() < 0 || e.getGrade() > 2) {
			return "grade 必须为 0（RT）/1（异常比例）/2（异常数）";
		}
		if (e.getCount() == null || e.getCount() < 0) {
			return "count 必须大于等于 0";
		}
		if (e.getTimeWindow() == null || e.getTimeWindow() <= 0) {
			return "timeWindow（熔断时长）必须大于 0";
		}
		// 慢调用比例策略：字段名是 slowRatioThreshold（不是 slowRatio），缺省给 0.5
		if (e.getGrade() == 0 && e.getSlowRatioThreshold() == null) {
			e.setSlowRatioThreshold(0.5);
		}
		return null;
	}

}
