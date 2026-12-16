package com.cloudwaer.admin.serve.controller;

import com.cloudwaer.admin.api.dto.SysMqConfigDTO;
import com.cloudwaer.admin.serve.service.SysMqConfigService;
import com.cloudwaer.common.core.annotation.PermissionCode;
import com.cloudwaer.common.core.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * MQ 连接配置控制器（管理 RabbitMQ 连接地址/账号，激活配置供 MQ 页面代理查询）
 *
 * @author cloudwaer
 */
@Slf4j
@RestController
@RequestMapping("/admin/mq-config")
@Tag(name = "MQ 连接配置", description = "RabbitMQ 连接配置管理接口")
public class MqConfigController {

	@Autowired
	private SysMqConfigService mqConfigService;

	/**
	 * 配置列表
	 */
	@GetMapping("/list")
	@PermissionCode("admin:mq-config:view")
	@Operation(summary = "MQ 配置列表", description = "查询全部 MQ 连接配置（不含密码）")
	public Result<List<SysMqConfigDTO>> list() {
		return Result.success(mqConfigService.listConfigs());
	}

	/**
	 * 新增配置
	 */
	@PostMapping("/save")
	@PermissionCode("admin:mq-config:add")
	@Operation(summary = "新增 MQ 配置", description = "创建 MQ 连接配置")
	public Result<Boolean> save(@RequestBody SysMqConfigDTO dto) {
		mqConfigService.saveConfig(dto);
		return Result.success(Boolean.TRUE);
	}

	/**
	 * 更新配置（密码留空不修改）
	 */
	@PutMapping("/update")
	@PermissionCode("admin:mq-config:edit")
	@Operation(summary = "更新 MQ 配置", description = "更新 MQ 连接配置，密码留空表示不修改")
	public Result<Boolean> update(@RequestBody SysMqConfigDTO dto) {
		mqConfigService.updateConfig(dto);
		return Result.success(Boolean.TRUE);
	}

	/**
	 * 删除配置
	 */
	@DeleteMapping("/delete")
	@PermissionCode("admin:mq-config:delete")
	@Operation(summary = "删除 MQ 配置", description = "删除指定 MQ 连接配置")
	public Result<Boolean> delete(@RequestParam Long id) {
		mqConfigService.deleteConfig(id);
		return Result.success(Boolean.TRUE);
	}

	/**
	 * 激活配置（全局仅一条激活，MQ 页面按激活配置查询）
	 */
	@PostMapping("/activate")
	@PermissionCode("admin:mq-config:activate")
	@Operation(summary = "激活 MQ 配置", description = "将指定配置设为激活，其他配置自动失活")
	public Result<Boolean> activate(@RequestParam Long id) {
		mqConfigService.activateConfig(id);
		return Result.success(Boolean.TRUE);
	}

	/**
	 * 测试连接（支持保存前用表单直测）
	 */
	@PostMapping("/test")
	@PermissionCode("admin:mq-config:test")
	@Operation(summary = "测试 MQ 连接", description = "按配置或表单内容测试 Management API 连通性")
	public Result<Map<String, String>> test(@RequestBody SysMqConfigDTO dto) {
		String version = mqConfigService.testConfig(dto);
		return Result.success(Map.of("version", version));
	}

}
