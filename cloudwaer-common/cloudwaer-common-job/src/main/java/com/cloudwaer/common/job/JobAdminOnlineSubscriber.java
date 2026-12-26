package com.cloudwaer.common.job;

import com.cloudwaer.common.job.config.JobExecutorProperties;
import com.cloudwaer.common.job.event.JobEventPublisher;
import com.cloudwaer.common.mq.stream.RedisStreamSubscriber;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;

import java.net.InetAddress;
import java.util.Map;

/**
 * 「调度中心上线」事件订阅者（执行器侧）。
 *
 * <p>
 * 调度中心重启后广播 {@code job.admin.online}，本订阅者收到即让健康探测缓存失效 —— 下一个任务触发点马上重新判定并把任务交回
 * XXL-JOB，不用等低频兜底间隔。
 * </p>
 *
 * <p>
 * 【能解决什么】业务侧本地兜底尽快停止，不再多跑一轮； 【不能解决什么】执行器在调度中心完成注册仍受上游 {@code ExecutorRegistryThread} 的 30
 * 秒心跳约束。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
public class JobAdminOnlineSubscriber {

	private final ObjectProvider<RedisStreamSubscriber> subscriberProvider;

	private final JobExecutorHealth health;

	private final Environment environment;

	private final ObjectProvider<JobHandlerReporter> reporterProvider;

	private final JobExecutorProperties properties;

	public JobAdminOnlineSubscriber(ObjectProvider<RedisStreamSubscriber> subscriberProvider, JobExecutorHealth health,
			Environment environment, ObjectProvider<JobHandlerReporter> reporterProvider,
			JobExecutorProperties properties) {
		this.subscriberProvider = subscriberProvider;
		this.health = health;
		this.environment = environment;
		this.reporterProvider = reporterProvider;
		this.properties = properties;
	}

	@EventListener(ApplicationReadyEvent.class)
	public void subscribe() {
		if (!properties.isEnabled()) {
			log.debug("[job] 执行器未启用（cloudwaer.job.enabled=false），跳过调度中心上线事件订阅");
			return;
		}
		RedisStreamSubscriber subscriber = subscriberProvider.getIfAvailable();
		if (subscriber == null) {
			// common-mq 的降级通道没装配（可能没引 common-mq / 关闭了 redis-stream）：仅失去「上线即感知」能力
			log.warn("[job] 未装配 Redis Stream 订阅器，跳过调度中心上线事件订阅（不影响本地兜底）");
			return;
		}
		String appname = environment.getProperty("spring.application.name", "cloudwaer-executor");
		// 每个实例独立消费组：Stream 同组是「竞争消费」，共用一个组会导致事件只被某一个实例收到。
		// 组名用「服务名-主机-端口」的稳定标识（而不是对象 hash）：进程重启后仍是同一个组，
		// 旧的 PEL 未确认消息才能被 XCLAIM 巡检认领重投。
		String instanceId = appname + "-" + localHostTag() + "-" + environment.getProperty("server.port", "0");
		subscriber.subscribe("job-admin-online-" + instanceId, instanceId, this::onMessage);
		log.info("[job] 已订阅调度中心上线事件（独立消费组，广播语义）: groupSuffix=job-admin-online-{}, consumer={}", instanceId, instanceId);
	}

	private String localHostTag() {
		try {
			String host = InetAddress.getLocalHost().getHostName();
			return host == null || host.isBlank() ? "local" : host.replaceAll("[^a-zA-Z0-9-]", "");
		}
		catch (Exception e) {
			return "local";
		}
	}

	private void onMessage(Map<String, String> body) {
		// 兼容字段命名差异：优先 topic，其次 tag / payload 兜底匹配
		String topic = body.get("topic");
		if (topic == null || topic.isEmpty()) {
			topic = body.get("tag");
		}
		String payload = body.get("payload");
		boolean adminOnline = JobEventPublisher.EVENT_ADMIN_ONLINE.equals(topic)
				|| (payload != null && payload.contains(JobEventPublisher.EVENT_ADMIN_ONLINE));
		log.info("[job] 收到调度中心事件: topic={}, adminOnline={}, keys={}", topic, adminOnline, body.keySet());
		if (adminOnline) {
			health.invalidate();
			// 调度中心重启后内存里的 handler 名单已丢失，立即重报一次
			JobHandlerReporter reporter = reporterProvider.getIfAvailable();
			if (reporter != null) {
				reporter.reportNow();
			}
		}
	}

}
