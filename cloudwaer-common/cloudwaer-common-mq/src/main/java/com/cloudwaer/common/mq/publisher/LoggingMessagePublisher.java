package com.cloudwaer.common.mq.publisher;

import lombok.extern.slf4j.Slf4j;

/**
 * 降级实现（cloudwaer.mq.enabled=false，或未配置时的默认）：只记日志，不依赖任何 broker。
 *
 * @author cloudwaer
 */
@Slf4j
public class LoggingMessagePublisher implements MessagePublisher {

	@Override
	public void send(String topic, String tag, String payload) {
		log.info("[MQ] 消息已记录(未开启MQ): topic={}, tag={}, payload={}", topic, tag, payload);
	}

}
