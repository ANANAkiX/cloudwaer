package com.cloudwaer.common.job.event;

/**
 * 定时任务事件发布 SPI。
 *
 * <p>
 * 抽象掉具体传输（RabbitMQ / Redis Stream / 仅日志），由 common-mq 存在时自动接入
 * {@code MessagePublisher}；不存在时使用 {@link #NOOP} 实现，保证 common-job 可以独立使用。
 * </p>
 *
 * @author cloudwaer
 */
public interface JobEventPublisher {

	/** 调度中心恢复上线 */
	String EVENT_ADMIN_ONLINE = "job.admin.online";

	/** 执行器注册连续失败 */
	String EVENT_REGISTRY_FAILED = "job.registry.failed";

	/** 空实现 */
	JobEventPublisher NOOP = (type, payload) -> {
	};

	/**
	 * 发布事件。
	 * @param type 事件类型（见本接口常量）
	 * @param payload JSON 字符串（可为空）
	 */
	void publish(String type, String payload);

}
