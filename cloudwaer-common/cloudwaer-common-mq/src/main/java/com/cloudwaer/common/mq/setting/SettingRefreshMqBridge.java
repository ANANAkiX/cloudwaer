package com.cloudwaer.common.mq.setting;

import com.cloudwaer.common.core.constant.CommonConstants;
import com.cloudwaer.common.core.event.SettingPublishedEvent;
import com.cloudwaer.common.mq.config.MqProperties;
import com.cloudwaer.common.mq.log.MqLogRecorder;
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
 * <p>
 * 广播结果同步记入 mq_message_log（send，topic=交换机名）；记录失败不影响广播。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
public class SettingRefreshMqBridge {

	private final MqProperties mqProperties;

	private final RabbitTemplate rabbitTemplate;

	private final MqLogRecorder mqLogRecorder;

	public SettingRefreshMqBridge(MqProperties mqProperties, RabbitTemplate rabbitTemplate,
			MqLogRecorder mqLogRecorder) {
		this.mqProperties = mqProperties;
		this.rabbitTemplate = rabbitTemplate;
		this.mqLogRecorder = mqLogRecorder;
	}

	@EventListener
	public void onSettingPublished(SettingPublishedEvent event) {
		if (!mqProperties.isEnabled()) {
			return;
		}
		long start = System.currentTimeMillis();
		try {
			rabbitTemplate.convertAndSend(CommonConstants.MQ_SETTING_REFRESH_EXCHANGE, "", event.getPublishTime());
			mqLogRecorder.recordSend(CommonConstants.MQ_SETTING_REFRESH_EXCHANGE, null, event.getPublishTime(), true,
					null, (int) (System.currentTimeMillis() - start));
			log.info("[SettingMq] 设置发布事件已广播: publishTime={}", event.getPublishTime());
		}
		catch (Exception e) {
			mqLogRecorder.recordSend(CommonConstants.MQ_SETTING_REFRESH_EXCHANGE, null, event.getPublishTime(), false,
					e.getMessage(), (int) (System.currentTimeMillis() - start));
			log.warn("[SettingMq] 设置发布事件广播失败（Redis pub/sub 通道仍在）: {}", e.getMessage());
		}
	}

}
