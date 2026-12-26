package com.cloudwaer.common.mq.publisher;

import com.cloudwaer.common.mq.config.MqProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Redis Stream 消息发布（MQ 不可用时的降级通道）。
 *
 * <p>
 * 相比 Pub/Sub，Stream 有持久化 + 消费位点 + PEL 未确认列表，消费者离线或崩溃后消息不丢。 写入后用 {@code XTRIM MAXLEN ~ N}
 * 近似裁剪，避免流无限增长。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
public class RedisStreamMessagePublisher implements MessagePublisher {

	private final StringRedisTemplate redisTemplate;

	private final MqProperties properties;

	public RedisStreamMessagePublisher(StringRedisTemplate redisTemplate, MqProperties properties) {
		this.redisTemplate = redisTemplate;
		this.properties = properties;
	}

	@Override
	public void send(String topic, String tag, String payload) {
		MqProperties.Fallback fallback = properties.getFallback();
		Map<String, String> body = new LinkedHashMap<>();
		body.put("topic", topic == null ? "" : topic);
		body.put("tag", tag == null ? "" : tag);
		body.put("payload", payload == null ? "" : payload);
		body.put("ts", String.valueOf(System.currentTimeMillis()));
		redisTemplate.opsForStream().add(StreamRecords.string(body).withStreamKey(fallback.getStreamKey()));
		Long trimmed = redisTemplate.opsForStream().trim(fallback.getStreamKey(), fallback.getMaxLen(), true);
		log.debug("[mq] 已写入 Redis Stream: key={}, topic={}, trimmed={}", fallback.getStreamKey(), topic, trimmed);
	}

}
