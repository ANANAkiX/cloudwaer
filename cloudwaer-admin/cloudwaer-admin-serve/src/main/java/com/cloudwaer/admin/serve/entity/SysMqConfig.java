package com.cloudwaer.admin.serve.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.cloudwaer.common.core.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * MQ 连接配置实体（RabbitMQ Management API 连接信息）
 *
 * @author cloudwaer
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_mq_config")
public class SysMqConfig extends BaseEntity {

	/**
	 * 配置名称
	 */
	private String name;

	/**
	 * Management API 地址（如 http://localhost:15672）
	 */
	private String managementUrl;

	/**
	 * 连接账号
	 */
	private String username;

	/**
	 * 连接密码（与 sys_database_connection 一致暂存明文，后续可统一加密）
	 */
	private String password;

	/**
	 * 描述
	 */
	private String description;

	/**
	 * 是否激活（1-激活，0-未激活；全局仅一条为 1，MQ 页面按激活配置查询）
	 */
	private Integer isActive;

}
