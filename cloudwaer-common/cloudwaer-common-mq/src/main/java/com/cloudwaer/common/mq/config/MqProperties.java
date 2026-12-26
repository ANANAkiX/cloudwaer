package com.cloudwaer.common.mq.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * MQ 开关与降级配置。
 *
 * <p>
 * {@code cloudwaer.mq.enabled=true} 时走真实 RabbitMQ；false（默认）跳过 Rabbit， 直接走
 * {@code fallback} 里的降级通道。发送链路按 RabbitMQ → Redis Stream → 仅日志 依次降级。
 * </p>
 *
 * @author cloudwaer
 */
@Data
@ConfigurationProperties(prefix = "cloudwaer.mq")
public class MqProperties {

	/** 是否对接真实 RabbitMQ（false：跳过 Rabbit，走 fallback 通道） */
	private boolean enabled = false;

	/** 降级通道配置 */
	private Fallback fallback = new Fallback();

	@Data
	public static class Fallback {

		/** 是否启用 Redis Stream 降级通道（MQ 不可用时靠它保证消息不丢） */
		private boolean redisStreamEnabled = true;

		/** Stream key */
		private String streamKey = "cloudwaer:mq:events";

		/** 近似最大长度（XADD MAXLEN ~ N），防止流无限增长 */
		private long maxLen = 10000L;

		/** 消费组前缀，最终组名 = 前缀:业务后缀 */
		private String consumerGroupPrefix = "cloudwaer";

		/** PEL 巡检间隔（毫秒）：多久扫一次未确认消息 */
		private long pendingScanIntervalMs = 60_000L;

		/** 未确认消息的最小空闲时间（毫秒）：超过则认领重投 */
		private long pendingMinIdleMs = 60_000L;

	}

}
