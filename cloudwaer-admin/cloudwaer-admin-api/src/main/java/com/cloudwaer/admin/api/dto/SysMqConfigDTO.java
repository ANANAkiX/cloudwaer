package com.cloudwaer.admin.api.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;

/**
 * MQ 连接配置 DTO
 *
 * @author cloudwaer
 */
@Data
public class SysMqConfigDTO implements Serializable {

	private static final long serialVersionUID = 1L;

	/**
	 * 主键（序列化为字符串，避免前端精度丢失）
	 */
	@JsonFormat(shape = JsonFormat.Shape.STRING)
	private Long id;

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
	 * 连接密码（编辑时留空表示不修改）
	 */
	private String password;

	/**
	 * 描述
	 */
	private String description;

	/**
	 * 是否激活（1-激活，0-未激活）
	 */
	private Integer isActive;

}
