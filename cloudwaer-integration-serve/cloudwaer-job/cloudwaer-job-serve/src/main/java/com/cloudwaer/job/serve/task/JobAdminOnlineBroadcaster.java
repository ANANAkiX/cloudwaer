package com.cloudwaer.job.serve.task;

import com.cloudwaer.common.job.event.JobEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 调度中心启动完成后广播「已上线」事件（写 Redis Stream）。
 *
 * <p>
 * 各执行器侧的 {@code JobAdminOnlineSubscriber} 收到后立刻失效健康探测缓存，尽快把定时任务交回 XXL-JOB，
 * 不用等 10 分钟的低频兜底探测。这里直接用 StringRedisTemplate 写流（调度中心自身不引入 MQ 依赖），
 * 字段与 {@code RedisStreamMessagePublisher} 保持一致；Redis 不可用时只记日志，执行器仍会按兜底间隔恢复。
 * </p>
 *
 * @author cloudwaer
 */
@Component
public class JobAdminOnlineBroadcaster {

	private static final Logger log = LoggerFactory.getLogger(JobAdminOnlineBroadcaster.class);

	private final StringRedisTemplate redisTemplate;

	@Value("${cloudwaer.mq.fallback.stream-key:cloudwaer:mq:events}")
	private String streamKey;

	@Value("${cloudwaer.mq.fallback.max-len:10000}")
	private long maxLen;

	@Value("${server.port:5008}")
	private String port;

	public JobAdminOnlineBroadcaster(StringRedisTemplate redisTemplate) {
		this.redisTemplate = redisTemplate;
	}

	@EventListener(ApplicationReadyEvent.class)
	public void onReady() {
		try {
			Map<String, String> body = new LinkedHashMap<>();
			body.put("topic", JobEventPublisher.EVENT_ADMIN_ONLINE);
			body.put("tag", JobEventPublisher.EVENT_ADMIN_ONLINE);
			body.put("payload", "{\"port\":\"" + port + "\",\"ts\":" + System.currentTimeMillis() + "}");
			body.put("ts", String.valueOf(System.currentTimeMillis()));
			redisTemplate.opsForStream().add(StreamRecords.string(body).withStreamKey(streamKey));
			redisTemplate.opsForStream().trim(streamKey, maxLen, true);
			log.info("[job] 已广播调度中心上线事件: key={}, type={}", streamKey, JobEventPublisher.EVENT_ADMIN_ONLINE);
		}
		catch (Exception e) {
			log.warn("[job] 广播调度中心上线事件失败（执行器将按兜底间隔恢复）: {}", e.getMessage());
		}
	}

}
