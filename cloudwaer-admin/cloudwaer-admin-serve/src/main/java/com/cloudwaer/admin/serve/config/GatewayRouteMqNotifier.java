package com.cloudwaer.admin.serve.config;

import com.cloudwaer.common.core.constant.CommonConstants;
import com.cloudwaer.common.mq.config.MqProperties;
import com.cloudwaer.common.mq.log.MqLogRecorder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

/**
 * 网关动态路由刷新事件发布器（MQ 广播）。
 *
 * <p>
 * 仅 {@code cloudwaer.mq.enabled=true} 时真正发送；事件走 fanout 交换机，每个网关实例以匿名队列绑定，
 * 保证多实例全部刷新、网关暂未启动时事件排队不丢。关闭 MQ 时由 admin 走原 HTTP 逐实例通知兜底。
 * </p>
 *
 * <p>
 * 触发来源：① admin 路由增删改（事务提交后）；② 手动「刷新路由」；③ admin 消费
 * {@code cloudwaer.gateway.route.pull-failed}（网关启动拉路由失败的上报）。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
@Component
public class GatewayRouteMqNotifier {

	@Autowired
	private MqProperties mqProperties;

	@Autowired
	private RabbitTemplate rabbitTemplate;

	@Autowired
	private MqLogRecorder mqLogRecorder;

	/**
	 * durable fanout 交换机（声明幂等；enabled=false 无连接时不会实际声明）
	 */
	@Bean
	public FanoutExchange gatewayRouteRefreshExchange() {
		return new FanoutExchange(CommonConstants.MQ_GATEWAY_ROUTE_REFRESH_EXCHANGE, true, false);
	}

	/**
	 * 发布路由刷新事件（MQ 关闭时静默跳过，由调用方走 HTTP 兜底）
	 */
	public void publishRefresh() {
		if (!mqProperties.isEnabled()) {
			return;
		}
		long start = System.currentTimeMillis();
		try {
			rabbitTemplate.convertAndSend(CommonConstants.MQ_GATEWAY_ROUTE_REFRESH_EXCHANGE, "", "refresh");
			mqLogRecorder.recordSend(CommonConstants.MQ_GATEWAY_ROUTE_REFRESH_EXCHANGE, null, "refresh", true, null,
					(int) (System.currentTimeMillis() - start));
			log.info("[GatewayRouteMq] 路由刷新事件已发布");
		}
		catch (Exception e) {
			mqLogRecorder.recordSend(CommonConstants.MQ_GATEWAY_ROUTE_REFRESH_EXCHANGE, null, "refresh", false,
					e.getMessage(), (int) (System.currentTimeMillis() - start));
			log.warn("[GatewayRouteMq] 路由刷新事件发布失败（本次变更已落库，可手动刷新路由补刷）: {}", e.getMessage());
		}
	}

}
