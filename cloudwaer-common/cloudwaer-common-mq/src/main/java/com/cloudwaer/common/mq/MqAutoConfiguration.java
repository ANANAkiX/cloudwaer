package com.cloudwaer.common.mq;

import com.cloudwaer.common.core.constant.CommonConstants;
import com.cloudwaer.common.core.config.GlobalSettingRefreshAware;
import com.cloudwaer.common.core.service.GlobalSettingService;
import com.cloudwaer.common.mq.config.MqProperties;
import com.cloudwaer.common.mq.publisher.LoggingMessagePublisher;
import com.cloudwaer.common.mq.publisher.MessagePublisher;
import com.cloudwaer.common.mq.publisher.RabbitMessagePublisher;
import com.cloudwaer.common.mq.setting.SettingRefreshMqBridge;
import com.cloudwaer.common.mq.setting.SettingRefreshMqListener;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import java.util.List;
import java.util.stream.Collectors;

/**
 * MQ 自动装配。
 *
 * <p>
 * 开关 {@code cloudwaer.mq.enabled}：true → {@link RabbitMessagePublisher}（真发 RabbitMQ）；
 * false / 缺省 → {@link LoggingMessagePublisher}（仅日志）。关闭时不建任何连接，应用无 broker 也能启动。
 * enabled=true 时另装配「设置发布广播」桥接与消费端（各实例匿名队列绑定
 * {@link CommonConstants#MQ_SETTING_REFRESH_EXCHANGE}，与 Redis pub/sub 通道双通道互备）。
 * </p>
 *
 * @author cloudwaer
 */
@AutoConfiguration
@ConditionalOnClass(RabbitTemplate.class)
@EnableConfigurationProperties(MqProperties.class)
public class MqAutoConfiguration {

	@Bean
	@ConditionalOnProperty(prefix = "cloudwaer.mq", name = "enabled", havingValue = "true")
	@ConditionalOnMissingBean
	public MessagePublisher rabbitMessagePublisher(RabbitTemplate rabbitTemplate) {
		return new RabbitMessagePublisher(rabbitTemplate);
	}

	@Bean
	@ConditionalOnMissingBean(MessagePublisher.class)
	public MessagePublisher loggingMessagePublisher() {
		return new LoggingMessagePublisher();
	}

	/**
	 * 设置发布广播 fanout 交换机（各服务实例匿名队列绑定，消费端 @QueueBinding 亦幂等声明）
	 */
	@Bean
	@ConditionalOnProperty(prefix = "cloudwaer.mq", name = "enabled", havingValue = "true")
	@ConditionalOnBean(GlobalSettingService.class)
	public FanoutExchange settingRefreshExchange() {
		return new FanoutExchange(CommonConstants.MQ_SETTING_REFRESH_EXCHANGE, true, false);
	}

	/**
	 * 设置发布事件 → MQ 广播桥接（发布节点装配；无事件则不发）
	 */
	@Bean
	@ConditionalOnProperty(prefix = "cloudwaer.mq", name = "enabled", havingValue = "true")
	@ConditionalOnBean(GlobalSettingService.class)
	public SettingRefreshMqBridge settingRefreshMqBridge(MqProperties mqProperties, RabbitTemplate rabbitTemplate) {
		return new SettingRefreshMqBridge(mqProperties, rabbitTemplate);
	}

	/**
	 * 设置发布广播消费端（各服务实例装配；匿名队列 + fanout 绑定）
	 */
	@Bean
	@ConditionalOnProperty(prefix = "cloudwaer.mq", name = "enabled", havingValue = "true")
	@ConditionalOnBean(GlobalSettingService.class)
	public SettingRefreshMqListener settingRefreshMqListener(GlobalSettingService globalSettingService,
			ObjectProvider<GlobalSettingRefreshAware> awareProvider) {
		List<GlobalSettingRefreshAware> awareList = awareProvider.orderedStream().collect(Collectors.toList());
		return new SettingRefreshMqListener(globalSettingService, awareList);
	}

}
