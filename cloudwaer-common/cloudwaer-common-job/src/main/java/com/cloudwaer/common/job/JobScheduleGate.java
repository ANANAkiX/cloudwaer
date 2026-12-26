package com.cloudwaer.common.job;

import com.cloudwaer.common.job.config.JobExecutorProperties;
import org.springframework.util.StringUtils;

/**
 * 调度接管状态。
 *
 * <p>
 * 只有「执行器已启用（cloudwaer.job.enabled=true）」且「配置了调度中心地址」且「调度中心当前可达」时才返回 true —— 后者保证 job 挂掉后
 * 各服务的 {@code @Scheduled} 兜底能自动接管，定时任务不中断； 执行器禁用（如单体默认）时永远走本地兜底。
 * </p>
 *
 * @author cloudwaer
 */
public class JobScheduleGate {

	private final JobExecutorProperties properties;

	private final JobExecutorHealth health;

	public JobScheduleGate(JobExecutorProperties properties, JobExecutorHealth health) {
		this.properties = properties;
		this.health = health;
	}

	/**
	 * 是否已由 XXL-JOB 接管调度
	 */
	public boolean isXxlActive() {
		return properties.isEnabled() && StringUtils.hasText(properties.getAdminAddresses()) && health.isXxlAvailable();
	}

}
