package com.cloudwaer.common.mq.publisher;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

/**
 * RabbitMQ 实现：经默认交换机（""）按 routingKey=topic 路由到同名队列，tag 落消息头。
 *
 * @author cloudwaer
 */
@Slf4j
public class RabbitMessagePublisher implements MessagePublisher {

	private final RabbitTemplate rabbitTemplate;

	public RabbitMessagePublisher(RabbitTemplate rabbitTemplate) {
		this.rabbitTemplate = rabbitTemplate;
	}

	@Override
	public void send(String topic, String tag, String payload) {
		rabbitTemplate.convertAndSend("", topic, payload, message -> {
			if (tag != null && !tag.isBlank()) {
				message.getMessageProperties().setHeader("x-mq-tag", tag);
			}
			return message;
		});
		log.debug("[MQ] 已发送: topic={}, tag={}", topic, tag);
	}

}
