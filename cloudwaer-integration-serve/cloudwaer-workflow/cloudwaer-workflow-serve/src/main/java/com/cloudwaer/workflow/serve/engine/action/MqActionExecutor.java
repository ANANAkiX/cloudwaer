package com.cloudwaer.workflow.serve.engine.action;

import com.cloudwaer.common.mq.log.MqLogRecorder;
import com.cloudwaer.common.mq.publisher.MessagePublisher;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * MQ 动作执行器：发送消息到队列
 * <p>
 * config: {"topic":"xxx","tag":"xxx","payload":"xxx"}
 * <p>
 * 经 {@link MessagePublisher} 统一出口：cloudwaer.mq.enabled=true 走 RabbitMQ，false 只记日志。
 * 每次动作执行记 mq_message_log（exec，含流程上下文）；发送层另记 send，两层互补。
 */
@Slf4j
@Component
public class MqActionExecutor implements ActionExecutor {

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private MessagePublisher messagePublisher;

	@Autowired
	private MqLogRecorder mqLogRecorder;

	@Override
	public String getActionType() {
		return "mq";
	}

	@Override
	public void execute(ActionContext context, String config) {
		long start = System.currentTimeMillis();
		String detail = buildDetail(context);
		String topic = null;
		String payload = null;
		try {
			JsonNode root = objectMapper.readTree(config);
			topic = root.has("topic") ? root.get("topic").asText() : null;
			String tag = root.has("tag") ? root.get("tag").asText() : "";
			payload = root.has("payload") ? root.get("payload").asText() : "";

			if (topic == null || topic.isBlank()) {
				log.warn("[MQ] topic 为空，跳过: config={}", config);
				mqLogRecorder.recordExec(null, config, false, "topic 为空", detail,
						(int) (System.currentTimeMillis() - start));
				return;
			}

			messagePublisher.send(topic, tag, payload);
			mqLogRecorder.recordExec(topic, payload, true, null, detail, (int) (System.currentTimeMillis() - start));
		}
		catch (Exception e) {
			mqLogRecorder.recordExec(topic != null ? topic : null, payload != null ? payload : config, false,
					e.getMessage(), detail, (int) (System.currentTimeMillis() - start));
			log.error("[MQ] 发送失败: config={}, err={}", config, e.getMessage(), e);
		}
	}

	/** 流程执行上下文（instanceId/taskId/nodeId/eventType/operator）→ JSON */
	private String buildDetail(ActionContext context) {
		if (context == null) {
			return null;
		}
		try {
			Map<String, String> ctx = new LinkedHashMap<>();
			ctx.put("instanceId", context.getInstanceId());
			ctx.put("taskId", context.getTaskId());
			ctx.put("nodeId", context.getNodeId());
			ctx.put("eventType", context.getEventType());
			ctx.put("operator", context.getOperator());
			return objectMapper.writeValueAsString(ctx);
		}
		catch (Exception e) {
			return null;
		}
	}

}
