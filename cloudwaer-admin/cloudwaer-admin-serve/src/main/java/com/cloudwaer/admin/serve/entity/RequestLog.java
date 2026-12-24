package com.cloudwaer.admin.serve.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 请求日志（sys_request_log，平台库）。
 * <p>
 * 独立字段集合、不继承 BaseEntity：日志表无 create_user/update_time 等审计列。
 */
@Data
@TableName("sys_request_log")
public class RequestLog {

	@TableId(type = IdType.AUTO)
	private Long id;

	/** 服务名 spring.application.name */
	private String service;

	/** 客户端 IP */
	private String ip;

	/** HTTP 方法 */
	private String httpMethod;

	/** 请求路径 */
	private String uri;

	/** 控制器类名 */
	private String className;

	/** 控制器方法名 */
	private String methodName;

	/** 是否成功 */
	private Boolean success;

	/** 级别 debug/info/error/exception */
	private String level;

	/** 错误摘要 */
	private String error;

	/** 请求时间 */
	private Date createTime;

}
