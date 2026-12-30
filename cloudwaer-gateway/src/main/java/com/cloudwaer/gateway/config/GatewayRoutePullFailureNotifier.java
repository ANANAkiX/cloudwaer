package com.cloudwaer.gateway.config;

import com.cloudwaer.common.core.constant.CommonConstants;
import com.cloudwaer.common.mq.log.MqLogRecorder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

/**
 * 网关「拉取路由失败」上报发布器。
 *
 * <p>
 * 网关先于 admin 启动时首次拉路由失败，把失败上报到持久化队列
 * {@link CommonConstants#MQ_GATEWAY_ROUTE_PULL_FAILED_QUEUE}（本组件同时声明该队列， 保证 admin
 * 尚未启动时消息不丢）；admin 消费后广播刷新事件触发本网关重拉。 仅 {@code cloudwaer.mq.enabled=true} 时装配。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "cloudwaer.mq", name = "enabled", havingValue = "true")
public class GatewayRoutePullFailureNotifier {

	/**
	 * 失败上报限流间隔：避免 LoadBalancer 缓存未更新期间的快速重拉形成广播风暴
	 */
	private static final long PUBLISH_INTERVAL_MS = 10_000;

	@Autowired
	private RabbitTemplate rabbitTemplate;

	@Autowired
	private MqLogRecorder mqLogRecorder;

	private final AtomicLong lastPublishTime = new AtomicLong(0);

	/**
	 * 持久化失败上报队列（与 admin 消费端声明幂等；admin 未启动时消息在队列中等待）
	 */
	@Bean
	public Queue gatewayRoutePullFailedQueue() {
		return QueueBuilder.durable(CommonConstants.MQ_GATEWAY_ROUTE_PULL_FAILED_QUEUE).build();
	}

	/**
	 * 上报拉取失败（10 秒限流；MQ 关闭时本组件不装配，调用方自行跳过）
	 */
	public void publishPullFailed(String reason) {
		long now = System.currentTimeMillis();
		long last = lastPublishTime.get();
		if (now - last < PUBLISH_INTERVAL_MS) {
			return;
		}
		if (!lastPublishTime.compareAndSet(last, now)) {
			return;
		}
		try {
			String payload = "gateway pull routes failed: " + reason;
			rabbitTemplate.convertAndSend("", CommonConstants.MQ_GATEWAY_ROUTE_PULL_FAILED_QUEUE, payload);
			mqLogRecorder.recordSend(CommonConstants.MQ_GATEWAY_ROUTE_PULL_FAILED_QUEUE, null, payload, true, null,
					null);
			log.info("[GatewayRouteMq] 已上报拉取路由失败，等待 admin 广播刷新事件: {}", reason);
		}
		catch (Exception e) {
			mqLogRecorder.recordSend(CommonConstants.MQ_GATEWAY_ROUTE_PULL_FAILED_QUEUE, null,
					"gateway pull routes failed: " + reason, false, e.getMessage(), null);
			log.warn("[GatewayRouteMq] 失败上报发布异常: {}", e.getMessage());
		}
	}

}
