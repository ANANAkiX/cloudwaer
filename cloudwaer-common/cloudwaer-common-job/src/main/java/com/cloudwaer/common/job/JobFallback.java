package com.cloudwaer.common.job;

import com.cloudwaer.common.core.util.RedisUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;

/**
 * 定时任务本地兜底执行器。
 *
 * <p>
 * 各任务的 {@code @Scheduled} 入口统一走这里：
 * </p>
 * <ul>
 * <li>调度中心可用 → 直接让位给 XXL-JOB，避免两条链路重复执行；</li>
 * <li>调度中心不可用（未配置 / 不可达 / 挂了）→ 本地执行，保证定时任务不中断；</li>
 * <li>多实例部署时用 Redis 抢占，避免所有实例同时兜底跑一遍。</li>
 * </ul>
 *
 * @author cloudwaer
 */
@Slf4j
public class JobFallback {

	private static final String LOCK_PREFIX = "cloudwaer:job:fallback:";

	private final JobScheduleGate gate;

	private final ObjectProvider<RedisUtil> redisUtilProvider;

	public JobFallback(JobScheduleGate gate, ObjectProvider<RedisUtil> redisUtilProvider) {
		this.gate = gate;
		this.redisUtilProvider = redisUtilProvider;
	}

	/**
	 * 执行兜底任务。
	 * @param jobName 任务名（用作分布式锁 key）
	 * @param lockSeconds 锁有效期，应不小于任务最长执行时间
	 * @param task 任务体
	 */
	public void run(String jobName, long lockSeconds, Runnable task) {
		if (gate.isXxlActive()) {
			log.debug("[job] 任务[{}]由 XXL-JOB 调度，本地兜底跳过", jobName);
			return;
		}
		RedisUtil redisUtil = redisUtilProvider.getIfAvailable();
		String lockKey = LOCK_PREFIX + jobName;
		boolean locked = false;
		if (redisUtil != null) {
			try {
				locked = Boolean.TRUE.equals(redisUtil.setIfAbsent(lockKey, "1", Math.max(5L, lockSeconds)));
				if (!locked) {
					log.debug("[job] 任务[{}]已被其它实例接管，跳过本次兜底", jobName);
					return;
				}
			}
			catch (Exception e) {
				// Redis 异常不阻断兜底执行，退化为单机执行
				log.warn("[job] 任务[{}]获取兜底锁失败，按单机执行: {}", jobName, e.getMessage());
			}
		}
		try {
			log.warn("[job] 调度中心不可用，任务[{}]改由本地兜底执行", jobName);
			task.run();
		}
		catch (Exception e) {
			log.error("[job] 兜底任务[{}]执行失败", jobName, e);
		}
		finally {
			if (locked && redisUtil != null) {
				try {
					redisUtil.delete(lockKey);
				}
				catch (Exception e) {
					log.debug("[job] 释放兜底锁失败: {}", e.getMessage());
				}
			}
		}
	}

}
