package com.cloudwaer.common.mq;

import com.cloudwaer.common.core.config.GlobalSettingRefreshAware;
import com.cloudwaer.common.core.constant.CommonConstants;
import com.cloudwaer.common.core.service.GlobalSettingService;
import com.cloudwaer.common.mq.config.MqProperties;
import com.cloudwaer.common.mq.publisher.FailoverMessagePublisher;
import com.cloudwaer.common.mq.publisher.LoggingMessagePublisher;
import com.cloudwaer.common.mq.publisher.MessagePublisher;
import com.cloudwaer.common.mq.publisher.RabbitMessagePublisher;
import com.cloudwaer.common.mq.publisher.RedisStreamMessagePublisher;
import com.cloudwaer.common.mq.setting.SettingRefreshMqBridge;
import com.cloudwaer.common.mq.setting.SettingRefreshMqListener;
import com.cloudwaer.common.mq.stream.RedisStreamSubscriber;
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
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * MQ 自动装配。
 *
 * <p>
 * 发送侧按「RabbitMQ → Redis Stream → 仅日志」构建故障转移链（{@link FailoverMessagePublisher}）：
 * {@code cloudwaer.mq.enabled=true} 才把 Rabbit
 * 放进链首；{@code cloudwaer.mq.fallback.redis-stream-enabled} 决定是否把 Redis Stream
 * 作为第二通道。任一通道发送失败自动落到下一通道，调用方无感知。
 * </p>
 *
 * <p>
 * 消费侧（Rabbit）仍是原来的 fanout 广播；Redis Stream 的消费用 {@link RedisStreamSubscriber} （阻塞读 + ack +
 * PEL），供各业务按需订阅。
 * </p>
 *
 * @author cloudwaer
 */
@AutoConfiguration
@ConditionalOnClass(RabbitTemplate.class)
@EnableConfigurationProperties(MqProperties.class)
public class MqAutoConfiguration {

	/**
	 * 发送通道链：Rabbit（可选）→ Redis Stream（可选）→ 仅日志
	 */
	@Bean
	@ConditionalOnMissingBean
	public MessagePublisher messagePublisher(MqProperties mqProperties,
			ObjectProvider<RabbitTemplate> rabbitTemplateProvider,
			ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
		List<MessagePublisher> chain = new ArrayList<>();
		if (mqProperties.isEnabled()) {
			RabbitTemplate rabbitTemplate = rabbitTemplateProvider.getIfAvailable();
			if (rabbitTemplate != null) {
				chain.add(new RabbitMessagePublisher(rabbitTemplate));
			}
		}
		if (mqProperties.getFallback().isRedisStreamEnabled()) {
			StringRedisTemplate redisTemplate = redisTemplateProvider.getIfAvailable();
			if (redisTemplate != null) {
				chain.add(new RedisStreamMessagePublisher(redisTemplate, mqProperties));
			}
		}
		chain.add(new LoggingMessagePublisher());
		return chain.size() == 1 ? chain.get(0) : new FailoverMessagePublisher(chain);
	}

	/**
	 * Redis Stream 订阅器（降级通道消费端）
	 */
	@Bean
	@ConditionalOnMissingBean
	@ConditionalOnProperty(prefix = "cloudwaer.mq.fallback", name = "redis-stream-enabled", havingValue = "true",
			matchIfMissing = true)
	public RedisStreamSubscriber redisStreamSubscriber(ObjectProvider<StringRedisTemplate> redisTemplateProvider,
			MqProperties mqProperties) {
		// 用 ObjectProvider 而非 @ConditionalOnBean：本类可能被组件扫描提前加载，那时 RedisTemplate 还没注册
		return new RedisStreamSubscriber(redisTemplateProvider, mqProperties);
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
