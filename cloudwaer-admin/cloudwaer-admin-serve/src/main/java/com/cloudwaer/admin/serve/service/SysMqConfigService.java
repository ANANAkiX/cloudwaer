package com.cloudwaer.admin.serve.service;

import com.cloudwaer.admin.api.dto.SysMqConfigDTO;
import com.cloudwaer.admin.serve.entity.SysMqConfig;

import java.util.List;

/**
 * MQ 连接配置服务
 *
 * @author cloudwaer
 */
public interface SysMqConfigService {

	/**
	 * 查询全部配置
	 */
	List<SysMqConfigDTO> listConfigs();

	/**
	 * 新增配置（isActive=1 时同时清除其他激活位）
	 */
	void saveConfig(SysMqConfigDTO dto);

	/**
	 * 更新配置（密码留空表示不修改）
	 */
	void updateConfig(SysMqConfigDTO dto);

	/**
	 * 删除配置
	 */
	void deleteConfig(Long id);

	/**
	 * 激活指定配置（全局仅一条激活）
	 */
	void activateConfig(Long id);

	/**
	 * 测试连接（dto 直连测试，id 非空时先落库读取）
	 * @return RabbitMQ 版本号
	 */
	String testConfig(SysMqConfigDTO dto);

	/**
	 * 获取当前激活配置（代理查询用）
	 * @return 激活配置，未配置时返回 null
	 */
	SysMqConfig getActiveConfig();

}
