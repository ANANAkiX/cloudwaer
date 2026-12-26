package com.cloudwaer.common.mq.publisher;

import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * 按顺序尝试的故障转移发布器：RabbitMQ → Redis Stream → 仅日志。
 *
 * <p>
 * 「MQ 不在线自动降级」的核心：每个通道发送失败只记 WARN 并继续下一个通道， 任何通道成功即返回；全部失败时退化为日志（等价
 * {@link LoggingMessagePublisher}），不抛异常打断调用方。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
public class FailoverMessagePublisher implements MessagePublisher {

	private final List<MessagePublisher> chain;

	public FailoverMessagePublisher(List<MessagePublisher> chain) {
		this.chain = chain;
	}

	@Override
	public void send(String topic, String tag, String payload) {
		for (int i = 0; i < chain.size(); i++) {
			MessagePublisher publisher = chain.get(i);
			try {
				publisher.send(topic, tag, payload);
				if (i > 0) {
					log.info("[mq] 已降级到 {} 通道发送: topic={}", publisher.getClass().getSimpleName(), topic);
				}
				return;
			}
			catch (Exception e) {
				log.warn("[mq] {} 通道发送失败，尝试下一通道: topic={}, err={}", publisher.getClass().getSimpleName(), topic,
						e.getMessage());
			}
		}
		log.error("[mq] 全部通道发送失败，消息丢弃: topic={}, tag={}", topic, tag);
	}

}
