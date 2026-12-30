package com.cloudwaer.admin.serve.config;

import com.cloudwaer.common.core.constant.CommonConstants;
import com.cloudwaer.common.mq.log.MqLogRecorder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 网关「拉取路由失败」上报的消费端。
 *
 * <p>
 * 网关先于 admin 启动时首次拉路由失败，会将失败上报到
 * {@link CommonConstants#MQ_GATEWAY_ROUTE_PULL_FAILED_QUEUE}（持久化队列，双方声明幂等）； admin
 * 就绪后消费本队列 → 广播刷新事件（fanout）→ 网关重拉路由。 仅 {@code cloudwaer.mq.enabled=true} 时装配。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "cloudwaer.mq", name = "enabled", havingValue = "true")
public class GatewayRoutePullFailedListener {

	@Autowired
	private GatewayRouteMqNotifier gatewayRouteMqNotifier;

	@Autowired
	private MqLogRecorder mqLogRecorder;

	@RabbitListener(
			queuesToDeclare = @Queue(name = CommonConstants.MQ_GATEWAY_ROUTE_PULL_FAILED_QUEUE, durable = "true"))
	public void onPullFailed(String message) {
		long start = System.currentTimeMillis();
		log.warn("[GatewayRouteMq] 收到网关拉路由失败上报（{}），广播刷新事件触发网关重拉", message);
		try {
			gatewayRouteMqNotifier.publishRefresh();
			mqLogRecorder.recordConsume(CommonConstants.MQ_GATEWAY_ROUTE_PULL_FAILED_QUEUE, message, true, null,
					"admin-pull-failed", (int) (System.currentTimeMillis() - start));
		}
		catch (Exception e) {
			mqLogRecorder.recordConsume(CommonConstants.MQ_GATEWAY_ROUTE_PULL_FAILED_QUEUE, message, false,
					e.getMessage(), "admin-pull-failed", (int) (System.currentTimeMillis() - start));
			throw e;
		}
	}

}
