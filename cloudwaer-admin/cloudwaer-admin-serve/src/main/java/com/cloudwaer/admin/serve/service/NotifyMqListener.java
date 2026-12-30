package com.cloudwaer.admin.serve.service;

import com.cloudwaer.admin.api.dto.SendMessageDTO;
import com.cloudwaer.common.mq.log.MqLogRecorder;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 站内信 MQ 消费端：监听 {@link SendMessageDTO#MQ_TOPIC} 队列 → 落库 sys_message + WS 推送。
 *
 * <p>
 * 仅 {@code cloudwaer.mq.enabled=true} 时装配（关闭时不建监听、不连 broker，保持「无 MQ 也能启动」）。 监听异常向上抛出，由
 * Spring AMQP 简单重试（boot yml：3 次）后不再入队，避免毒消息死循环。
 * </p>
 *
 * <p>
 * 消费结果同步记入 mq_message_log（consume）；记录失败不影响消费主链路。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "cloudwaer.mq", name = "enabled", havingValue = "true")
public class NotifyMqListener {

	@Autowired
	private MessageService messageService;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private MqLogRecorder mqLogRecorder;

	@RabbitListener(queuesToDeclare = @Queue(name = SendMessageDTO.MQ_TOPIC, durable = "true"))
	public void onNotify(String payload) throws Exception {
		long start = System.currentTimeMillis();
		SendMessageDTO dto = objectMapper.readValue(payload, SendMessageDTO.class);
		log.info("[NotifyMq] 收到站内信消息: title={}, receivers={}", dto.getTitle(),
				dto.getUserIds() == null ? 0 : dto.getUserIds().size());
		try {
			messageService.send(dto);
			mqLogRecorder.recordConsume(SendMessageDTO.MQ_TOPIC, payload, true, null, "admin-notify",
					(int) (System.currentTimeMillis() - start));
		}
		catch (Exception e) {
			mqLogRecorder.recordConsume(SendMessageDTO.MQ_TOPIC, payload, false, e.getMessage(), "admin-notify",
					(int) (System.currentTimeMillis() - start));
			throw e;
		}
	}

}
