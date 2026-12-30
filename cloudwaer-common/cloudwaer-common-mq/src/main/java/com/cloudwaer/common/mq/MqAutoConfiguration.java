package com.cloudwaer.common.mq;

import com.cloudwaer.common.mq.config.MqLogProperties;
import com.cloudwaer.common.mq.config.MqProperties;
import com.cloudwaer.common.mq.log.MqLogRecorder;
import com.cloudwaer.common.mq.publisher.LoggingMessagePublisher;
import com.cloudwaer.common.mq.publisher.MessagePublisher;
import com.cloudwaer.common.mq.publisher.RabbitMessagePublisher;
import com.cloudwaer.common.mq.setting.SettingRefreshMqBridge;
import com.cloudwaer.common.mq.setting.SettingRefreshMqListener;
import com.cloudwaer.common.core.config.GlobalSettingRefreshAware;
import com.cloudwaer.common.core.service.GlobalSettingService;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

import java.util.List;

/**
 * MQ 自动装配。
 *
 * <p>
 * 开关 {@code cloudwaer.mq.enabled}：true → {@link RabbitMessagePublisher}（真发 RabbitMQ）；
 * false / 缺省 → {@link LoggingMessagePublisher}（仅日志）。关闭时不建任何连接，应用无 broker 也能启动。
 * </p>
 *
 * <p>
 * 消息日志：{@code cloudwaer.mq.log.enabled=true} 时 {@link MqLogRecorder} 以独立 JDBC 数据源 直写
 * cloudwaer_mq 库（发送/消费/执行记录），失败仅告警不影响主链路。
 * </p>
 *
 * @author cloudwaer
 */
@AutoConfiguration
@ConditionalOnClass(RabbitTemplate.class)
@EnableConfigurationProperties({ MqProperties.class, MqLogProperties.class })
public class MqAutoConfiguration {

	@Bean(destroyMethod = "close")
	public MqLogRecorder mqLogRecorder(MqLogProperties logProperties, Environment environment) {
		String source = environment.getProperty("spring.application.name", "unknown");
		return new MqLogRecorder(logProperties, source);
	}

	/**
	 * 设置发布事件 → MQ fanout 广播桥接（仅 MQ 开启时；发布节点 JVM 内生效）
	 */
	@Bean
	@ConditionalOnProperty(prefix = "cloudwaer.mq", name = "enabled", havingValue = "true")
	public SettingRefreshMqBridge settingRefreshMqBridge(MqProperties mqProperties, RabbitTemplate rabbitTemplate,
			MqLogRecorder mqLogRecorder) {
		return new SettingRefreshMqBridge(mqProperties, rabbitTemplate, mqLogRecorder);
	}

	/**
	 * 设置发布广播消费端（匿名队列刷新本地快照；仅 MQ 开启时装配）
	 */
	@Bean
	@ConditionalOnProperty(prefix = "cloudwaer.mq", name = "enabled", havingValue = "true")
	public SettingRefreshMqListener settingRefreshMqListener(GlobalSettingService globalSettingService,
			List<GlobalSettingRefreshAware> refreshAwareList, MqLogRecorder mqLogRecorder) {
		return new SettingRefreshMqListener(globalSettingService, refreshAwareList, mqLogRecorder);
	}

	@Bean
	@ConditionalOnProperty(prefix = "cloudwaer.mq", name = "enabled", havingValue = "true")
	@ConditionalOnMissingBean
	public MessagePublisher rabbitMessagePublisher(RabbitTemplate rabbitTemplate, MqLogRecorder mqLogRecorder) {
		return new RabbitMessagePublisher(rabbitTemplate, mqLogRecorder);
	}

	@Bean
	@ConditionalOnMissingBean(MessagePublisher.class)
	public MessagePublisher loggingMessagePublisher(MqLogRecorder mqLogRecorder) {
		return new LoggingMessagePublisher(mqLogRecorder);
	}

}
