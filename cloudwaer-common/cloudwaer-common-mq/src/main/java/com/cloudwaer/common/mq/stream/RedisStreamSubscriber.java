package com.cloudwaer.common.mq.stream;

import com.cloudwaer.common.mq.config.MqProperties;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.PendingMessage;
import org.springframework.data.redis.connection.stream.PendingMessages;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Redis Stream 订阅器（降级通道消费端）。
 *
 * <p>
 * 读：{@code XREADGROUP ... BLOCK 30s} 阻塞读，没有消息时服务端挂住请求，有消息立即返回（非固定间隔轮询）。 确认：处理成功
 * {@code XACK} 移出 PEL；处理失败不 ack，留在 PEL。
 * </p>
 *
 * <p>
 * PEL 巡检：每 {@code pending-scan-interval-ms}（默认 60s）扫一次组内未确认消息， 超过
 * {@code pending-min-idle-ms}（默认 60s）未被确认的消息用 {@code XCLAIM} 认领到当前消费者并重投，
 * 覆盖「处理失败的毒消息」与「进程崩溃留下的死消费者」两种情况。
 * </p>
 *
 * <p>
 * 消费组语义：同组多实例<b>竞争消费</b>（不重复）；需要广播给每个实例时用不同的组后缀。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
public class RedisStreamSubscriber {

	private static final Duration BLOCK = Duration.ofSeconds(30);

	/** 单次巡检最多认领的消息数 */
	private static final int CLAIM_BATCH = 100;

	private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;

	private final MqProperties properties;

	private final Map<String, AtomicBoolean> running = new ConcurrentHashMap<>();

	public RedisStreamSubscriber(ObjectProvider<StringRedisTemplate> redisTemplateProvider, MqProperties properties) {
		this.redisTemplateProvider = redisTemplateProvider;
		this.properties = properties;
	}

	/**
	 * 订阅消息。
	 * @param groupSuffix 消费组后缀（最终组名 = 配置前缀:后缀），同组多实例竞争消费
	 * @param consumerName 消费者名，通常用实例标识
	 * @param handler 处理函数，抛异常表示处理失败（不 ack，留在 PEL 待巡检重投）
	 */
	public void subscribe(String groupSuffix, String consumerName, StreamMessageHandler handler) {
		StringRedisTemplate redisTemplate = redisTemplateProvider.getIfAvailable();
		if (redisTemplate == null) {
			log.warn("[mq] 无 StringRedisTemplate，跳过 Redis Stream 订阅: groupSuffix={}", groupSuffix);
			return;
		}
		String streamKey = properties.getFallback().getStreamKey();
		String group = properties.getFallback().getConsumerGroupPrefix() + ":" + groupSuffix;
		ensureGroup(redisTemplate, streamKey, group);
		AtomicBoolean alive = new AtomicBoolean(true);
		running.put(group + ":" + consumerName, alive);
		startReadLoop(redisTemplate, streamKey, group, consumerName, handler, alive);
		startPendingSweeper(redisTemplate, streamKey, group, consumerName, handler, alive);
		log.info("[mq] Redis Stream 订阅已启动: key={}, group={}, consumer={}, pendingScan={}ms", streamKey, group,
				consumerName, properties.getFallback().getPendingScanIntervalMs());
	}

	private void startReadLoop(StringRedisTemplate redisTemplate, String streamKey, String group, String consumerName,
			StreamMessageHandler handler, AtomicBoolean alive) {
		Thread thread = new Thread(() -> {
			while (alive.get()) {
				try {
					List<MapRecord<String, Object, Object>> records = redisTemplate.opsForStream()
						.read(org.springframework.data.redis.connection.stream.Consumer.from(group, consumerName),
								StreamReadOptions.empty().count(10).block(BLOCK),
								StreamOffset.create(streamKey, ReadOffset.lastConsumed()));
					if (records != null) {
						records.forEach(record -> process(redisTemplate, streamKey, group, record, handler));
					}
				}
				catch (Exception e) {
					if (!alive.get()) {
						return;
					}
					handleReadError(redisTemplate, streamKey, group, e);
				}
			}
		}, "redis-stream-" + group + "-" + consumerName);
		thread.setDaemon(true);
		thread.start();
	}

	private void startPendingSweeper(StringRedisTemplate redisTemplate, String streamKey, String group,
			String consumerName, StreamMessageHandler handler, AtomicBoolean alive) {
		long interval = Math.max(10_000L, properties.getFallback().getPendingScanIntervalMs());
		Thread sweeper = new Thread(() -> {
			while (alive.get()) {
				try {
					Thread.sleep(interval);
				}
				catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					return;
				}
				if (!alive.get()) {
					return;
				}
				try {
					sweepPending(redisTemplate, streamKey, group, consumerName, handler);
				}
				catch (Exception e) {
					log.warn("[mq] PEL 巡检失败: {}", e.getMessage());
				}
			}
		}, "redis-stream-sweep-" + group + "-" + consumerName);
		sweeper.setDaemon(true);
		sweeper.start();
	}

	/**
	 * 认领并重投超时未确认的消息
	 */
	private void sweepPending(StringRedisTemplate redisTemplate, String streamKey, String group, String consumerName,
			StreamMessageHandler handler) {
		long minIdleMs = Math.max(10_000L, properties.getFallback().getPendingMinIdleMs());
		PendingMessages pending = redisTemplate.opsForStream()
			.pending(streamKey, group, Range.unbounded(), CLAIM_BATCH);
		if (pending == null || pending.isEmpty()) {
			return;
		}
		List<RecordId> staleIds = new ArrayList<>();
		for (PendingMessage message : pending) {
			if (message.getElapsedTimeSinceLastDelivery().toMillis() >= minIdleMs) {
				staleIds.add(message.getId());
			}
		}
		if (staleIds.isEmpty()) {
			return;
		}
		List<MapRecord<String, Object, Object>> claimed = redisTemplate.opsForStream()
			.claim(streamKey, group, consumerName, Duration.ofMillis(minIdleMs), staleIds.toArray(new RecordId[0]));
		if (claimed == null || claimed.isEmpty()) {
			return;
		}
		log.warn("[mq] 认领并重投 {} 条超时未确认消息: group={}, consumer={}, minIdle={}ms", claimed.size(), group, consumerName,
				minIdleMs);
		claimed.forEach(record -> process(redisTemplate, streamKey, group, record, handler));
	}

	private void process(StringRedisTemplate redisTemplate, String streamKey, String group,
			MapRecord<String, Object, Object> record, StreamMessageHandler handler) {
		Map<String, String> body = new LinkedHashMap<>();
		record.getValue().forEach((k, v) -> body.put(String.valueOf(k), v == null ? null : String.valueOf(v)));
		try {
			handler.handle(body);
			redisTemplate.opsForStream().acknowledge(streamKey, group, record.getId());
		}
		catch (Exception e) {
			// 不 ack → 留在 PEL，由巡检认领重投
			log.error("[mq] Stream 消息处理失败（留在 PEL 待重投）: id={}, err={}", record.getId(), e.getMessage());
		}
	}

	private void handleReadError(StringRedisTemplate redisTemplate, String streamKey, String group, Exception e) {
		String message = String.valueOf(e.getMessage());
		if (message.contains("NOGROUP")) {
			// 流或消费组尚未创建（发布方还没写过），补建后继续
			ensureGroup(redisTemplate, streamKey, group);
		}
		log.warn("[mq] Stream 读取异常，5s 后重试: {}", message);
		try {
			Thread.sleep(5_000L);
		}
		catch (InterruptedException ie) {
			Thread.currentThread().interrupt();
		}
	}

	private void ensureGroup(StringRedisTemplate redisTemplate, String streamKey, String group) {
		try {
			redisTemplate.opsForStream().createGroup(streamKey, ReadOffset.from("0"), group);
			log.info("[mq] 已创建 Stream 消费组: key={}, group={}", streamKey, group);
		}
		catch (Exception e) {
			// BUSYGROUP：组已存在；流不存在：等发布方写入后由读取异常分支补建
			log.debug("[mq] 创建消费组跳过: {}", e.getMessage());
		}
	}

	@PreDestroy
	public void shutdown() {
		running.values().forEach(b -> b.set(false));
		running.clear();
	}

	/**
	 * 消息处理函数（避免与 Redis 的 Consumer 类型撞名，独立定义）
	 */
	@FunctionalInterface
	public interface StreamMessageHandler {

		void handle(Map<String, String> body) throws Exception;

	}

}
