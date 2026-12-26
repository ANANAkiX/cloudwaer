package com.cloudwaer.common.job;

import com.cloudwaer.common.job.config.JobExecutorProperties;
import com.cloudwaer.common.job.event.JobEventPublisher;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

import java.net.HttpURLConnection;
import java.net.URI;

/**
 * 调度中心健康探测（事件驱动为主、低频兜底为辅）。
 *
 * <p>
 * 探测策略：
 * </p>
 * <ul>
 * <li>当前判定为<b>可用</b>时，按 {@code health-interval-ms}（默认 10 分钟）低频兜底，避免定时轮询开销；</li>
 * <li>当前判定为<b>不可用</b>时，按 {@code health-fast-interval-ms}（默认 30
 * 秒）快速重探，保证调度中心恢复后能尽快交回；</li>
 * <li>收到「调度中心上线」事件（{@code job.admin.online}）时调用 {@link #invalidate()}
 * 立即失效缓存，下一次判定即重探；</li>
 * <li>连续失败达到 {@code health-failure-threshold}（默认 3）次时发布 {@code job.registry.failed} 事件并打
 * ERROR， 避免每 30 秒刷一次同样的告警。</li>
 * </ul>
 *
 * @author cloudwaer
 */
@Slf4j
public class JobExecutorHealth {

	private static final int CONNECT_TIMEOUT_MS = 2_000;

	private static final int READ_TIMEOUT_MS = 2_000;

	private final JobExecutorProperties properties;

	private volatile JobEventPublisher eventPublisher = JobEventPublisher.NOOP;

	private volatile boolean available;

	private volatile long lastCheckAt;

	/** 连续探测失败次数 */
	private volatile int consecutiveFailures;

	/** 是否已就本轮连续失败发过事件（避免刷屏） */
	private volatile boolean failureNotified;

	public JobExecutorHealth(JobExecutorProperties properties) {
		this.properties = properties;
	}

	public void setEventPublisher(JobEventPublisher eventPublisher) {
		this.eventPublisher = eventPublisher != null ? eventPublisher : JobEventPublisher.NOOP;
	}

	/**
	 * 调度中心是否可用（未启用执行器或未配置地址视为不可用，走本地兜底）
	 */
	public boolean isXxlAvailable() {
		if (!properties.isEnabled()) {
			return false;
		}
		String adminAddresses = properties.getAdminAddresses();
		if (!StringUtils.hasText(adminAddresses)) {
			return false;
		}
		long now = System.currentTimeMillis();
		long interval = available ? properties.getHealthIntervalMs() : properties.getHealthFastIntervalMs();
		if (now - lastCheckAt < interval) {
			return available;
		}
		synchronized (this) {
			if (System.currentTimeMillis() - lastCheckAt < interval) {
				return available;
			}
			String address = adminAddresses.split(",")[0].trim();
			boolean reachable = probe(address);
			lastCheckAt = System.currentTimeMillis();
			if (reachable) {
				if (!available) {
					log.info("[job] 调度中心恢复可用，定时任务交回 XXL-JOB 调度: {}", address);
				}
				available = true;
				consecutiveFailures = 0;
				failureNotified = false;
			}
			else {
				consecutiveFailures++;
				onProbeFailed(address);
			}
			return available;
		}
	}

	private void onProbeFailed(String address) {
		int threshold = Math.max(1, properties.getHealthFailureThreshold());
		if (available) {
			log.warn("[job] 调度中心不可达，定时任务切换为本地兜底执行（已连续失败 {} 次）: {}", consecutiveFailures, address);
			available = false;
		}
		if (consecutiveFailures >= threshold && !failureNotified) {
			failureNotified = true;
			log.error("[job] 调度中心连续 {} 次不可达，发布 {} 事件: {}", consecutiveFailures, JobEventPublisher.EVENT_REGISTRY_FAILED,
					address);
			eventPublisher.publish(JobEventPublisher.EVENT_REGISTRY_FAILED,
					"{\"adminAddress\":\"" + address + "\",\"failures\":" + consecutiveFailures + "}");
		}
	}

	/**
	 * 强制失效探测缓存（收到「调度中心上线」事件时调用），下一次判定立即重探
	 */
	public void invalidate() {
		lastCheckAt = 0L;
		log.info("[job] 收到调度中心上线事件，健康探测缓存已失效，下次任务触发将立即重新判定");
	}

	/**
	 * 最近一次探测是否可用（不打日志、不触发探测）
	 */
	public boolean currentState() {
		return available;
	}

	private boolean probe(String adminAddress) {
		HttpURLConnection connection = null;
		try {
			String healthUrl = adminAddress.endsWith("/") ? adminAddress + "actuator/health"
					: adminAddress + "/actuator/health";
			connection = (HttpURLConnection) URI.create(healthUrl).toURL().openConnection();
			connection.setRequestMethod("GET");
			connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
			connection.setReadTimeout(READ_TIMEOUT_MS);
			connection.setInstanceFollowRedirects(false);
			// 任何 HTTP 响应都说明调度中心进程在
			return connection.getResponseCode() > 0;
		}
		catch (Exception e) {
			log.debug("[job] 调度中心探测失败: {}", e.getMessage());
			return false;
		}
		finally {
			if (connection != null) {
				connection.disconnect();
			}
		}
	}

}
