package com.cloudwaer.common.mq.publisher;

import com.cloudwaer.common.mq.log.MqLogRecorder;
import lombok.extern.slf4j.Slf4j;

/**
 * 降级实现（cloudwaer.mq.enabled=false，或未配置时的默认）：只记日志，不依赖任何 broker。 同样记入
 * mq_message_log（send），便于服务器无 broker 时也能看到发送流水。
 *
 * @author cloudwaer
 */
@Slf4j
public class LoggingMessagePublisher implements MessagePublisher {

	private final MqLogRecorder mqLogRecorder;

	public LoggingMessagePublisher(MqLogRecorder mqLogRecorder) {
		this.mqLogRecorder = mqLogRecorder;
	}

	@Override
	public void send(String topic, String tag, String payload) {
		long start = System.currentTimeMillis();
		log.info("[MQ] 消息已记录(未开启MQ): topic={}, tag={}, payload={}", topic, tag, payload);
		mqLogRecorder.recordSend(topic, tag, payload, true, null, (int) (System.currentTimeMillis() - start));
	}

}
