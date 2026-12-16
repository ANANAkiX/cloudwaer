package com.cloudwaer.common.mq.publisher;

/**
 * 统一消息发送接口。业务只依赖本接口，不感知底层是 RabbitMQ 还是日志降级实现。
 *
 * @author cloudwaer
 */
public interface MessagePublisher {

	/**
	 * 发送消息。
	 * @param topic 主题/路由键（RabbitMQ 默认交换机下同名队列需已存在）
	 * @param tag 标签，可为空；作为消息头 {@code x-mq-tag} 传递
	 * @param payload 消息体
	 */
	void send(String topic, String tag, String payload);

}
