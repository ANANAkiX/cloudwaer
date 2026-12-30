package com.cloudwaer.common.mq.publisher;

import com.cloudwaer.common.mq.log.MqLogRecorder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

/**
 * RabbitMQ 实现：经默认交换机（""）按 routingKey=topic 路由到同名队列，tag 落消息头。 发送结果同步记入
 * mq_message_log（send）。
 *
 * @author cloudwaer
 */
@Slf4j
public class RabbitMessagePublisher implements MessagePublisher {

	private final RabbitTemplate rabbitTemplate;

	private final MqLogRecorder mqLogRecorder;

	public RabbitMessagePublisher(RabbitTemplate rabbitTemplate, MqLogRecorder mqLogRecorder) {
		this.rabbitTemplate = rabbitTemplate;
		this.mqLogRecorder = mqLogRecorder;
	}

	@Override
	public void send(String topic, String tag, String payload) {
		long start = System.currentTimeMillis();
		try {
			rabbitTemplate.convertAndSend("", topic, payload, message -> {
				if (tag != null && !tag.isBlank()) {
					message.getMessageProperties().setHeader("x-mq-tag", tag);
				}
				return message;
			});
			mqLogRecorder.recordSend(topic, tag, payload, true, null, (int) (System.currentTimeMillis() - start));
			log.debug("[MQ] 已发送: topic={}, tag={}", topic, tag);
		}
		catch (RuntimeException e) {
			mqLogRecorder.recordSend(topic, tag, payload, false, e.getMessage(),
					(int) (System.currentTimeMillis() - start));
			throw e;
		}
	}

}
