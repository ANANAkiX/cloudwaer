package com.cloudwaer.common.job.event;

import com.cloudwaer.common.mq.publisher.MessagePublisher;
import lombok.extern.slf4j.Slf4j;

/**
 * 基于 {@link MessagePublisher} 的事件发布实现（RabbitMQ → Redis Stream → 日志 自动降级）。
 *
 * @author cloudwaer
 */
@Slf4j
public class MqJobEventPublisher implements JobEventPublisher {

	private final MessagePublisher messagePublisher;

	public MqJobEventPublisher(MessagePublisher messagePublisher) {
		this.messagePublisher = messagePublisher;
	}

	@Override
	public void publish(String type, String payload) {
		try {
			messagePublisher.send(type, type, payload == null ? "" : payload);
		}
		catch (Exception e) {
			log.warn("[job] 发布事件失败: type={}, err={}", type, e.getMessage());
		}
	}

}
