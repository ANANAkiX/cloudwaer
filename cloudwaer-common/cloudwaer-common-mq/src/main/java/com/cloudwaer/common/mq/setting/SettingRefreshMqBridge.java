package com.cloudwaer.common.mq.setting;

import com.cloudwaer.common.core.constant.CommonConstants;
import com.cloudwaer.common.core.event.SettingPublishedEvent;
import com.cloudwaer.common.mq.config.MqProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.event.EventListener;

/**
 * 设置发布事件 → MQ fanout 广播桥接。
 *
 * <p>
 * 监听 {@link SettingPublishedEvent}（发布节点 JVM 内），将发布通知广播到
 * {@link CommonConstants#MQ_SETTING_REFRESH_EXCHANGE}，各服务实例以匿名队列消费刷新。 仅
 * {@code cloudwaer.mq.enabled=true} 时装配（由 MqAutoConfiguration 注册）。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
public class SettingRefreshMqBridge {

	private final MqProperties mqProperties;

	private final RabbitTemplate rabbitTemplate;

	public SettingRefreshMqBridge(MqProperties mqProperties, RabbitTemplate rabbitTemplate) {
		this.mqProperties = mqProperties;
		this.rabbitTemplate = rabbitTemplate;
	}

	@EventListener
	public void onSettingPublished(SettingPublishedEvent event) {
		if (!mqProperties.isEnabled()) {
			return;
		}
		try {
			rabbitTemplate.convertAndSend(CommonConstants.MQ_SETTING_REFRESH_EXCHANGE, "", event.getPublishTime());
			log.info("[SettingMq] 设置发布事件已广播: publishTime={}", event.getPublishTime());
		}
		catch (Exception e) {
			log.warn("[SettingMq] 设置发布事件广播失败（Redis pub/sub 通道仍在）: {}", e.getMessage());
		}
	}

}
