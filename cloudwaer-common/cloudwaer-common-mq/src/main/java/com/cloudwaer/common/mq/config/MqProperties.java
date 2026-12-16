package com.cloudwaer.common.mq.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * MQ 开关配置。
 *
 * <p>
 * {@code cloudwaer.mq.enabled=true} 时走真实 RabbitMQ；false（默认）降级为日志发送， 应用不依赖 broker 即可启动。
 * </p>
 *
 * @author cloudwaer
 */
@Data
@ConfigurationProperties(prefix = "cloudwaer.mq")
public class MqProperties {

	/** 是否对接真实 RabbitMQ（false：仅记录日志，默认） */
	private boolean enabled = false;

}
