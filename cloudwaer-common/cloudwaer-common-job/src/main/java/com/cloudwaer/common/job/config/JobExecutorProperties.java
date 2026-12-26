package com.cloudwaer.common.job.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * XXL-JOB 执行器配置。
 *
 * <p>
 * 只有配置了 {@code admin-addresses} 的服务才会注册执行器；未配置的服务（含单体 cloudwaer-boot）
 * 完全不参与调度，继续沿用 @Scheduled。
 * </p>
 *
 * @author cloudwaer
 */
@Data
@ConfigurationProperties(prefix = "cloudwaer.job")
public class JobExecutorProperties {

	/**
	 * 是否启用执行器注册（默认 true：只要配了 admin-addresses 就注册，微服务沿用旧行为）。 单体 cloudwaer-boot 默认
	 * false，用启动参数 {@code -y job} 打开。
	 */
	private boolean enabled = true;

	/**
	 * 调度中心地址，多个用逗号分隔（如 {@code http://127.0.0.1:8082/xxl-job-admin}）；为空则不注册执行器
	 */
	private String adminAddresses;

	/**
	 * 执行器注册名称，默认取 spring.application.name
	 */
	private String appname;

	/**
	 * 执行器注册地址（不填则自动推断；多网卡机器建议显式指定 http://内网IP:端口/）
	 */
	private String address;

	/**
	 * 执行器注册 IP（不填则自动推断）
	 */
	private String ip;

	/**
	 * 执行器监听端口。XXL-JOB 默认 9999 会与网关冲突，故改用 6000 段，各服务自行覆盖
	 */
	private int port = 6000;

	/**
	 * 通信令牌，必须与调度中心一致
	 */
	private String accessToken = "default_token";

	/**
	 * 任务日志目录（XXL-JOB 默认 /data/applogs 在 Windows 下不可用，改为工作目录相对路径）
	 */
	private String logPath = "./logs/xxl-job/jobhandler";

	/**
	 * 任务日志保留天数
	 */
	private int logRetentionDays = 7;

	/**
	 * 健康状态下的探测间隔（低频兜底），默认 10 分钟
	 */
	private long healthIntervalMs = 600_000L;

	/**
	 * 判定不可用后的快速重探间隔，默认 30 秒
	 */
	private long healthFastIntervalMs = 30_000L;

	/**
	 * 连续探测失败多少次后发布 job.registry.failed 事件并打 ERROR
	 */
	private int healthFailureThreshold = 3;

}
