package com.cloudwaer.gateway.config;

import com.cloudwaer.common.core.constant.CommonConstants;
import com.cloudwaer.common.mq.log.MqLogRecorder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.gateway.event.RefreshRoutesEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.ApplicationEventPublisherAware;
import org.springframework.stereotype.Component;

/**
 * 动态路由刷新事件消费端（MQ 广播）。
 *
 * <p>
 * 仅 {@code cloudwaer.mq.enabled=true} 时装配：每个网关实例以匿名队列绑定 fanout 交换机， admin 变更路由后广播事件 →
 * 本实例失效路由缓存并发布 RefreshRoutesEvent 重载路由。 实例重启会重建匿名队列，重启后收到的新事件继续生效；关闭 MQ 时走 admin HTTP
 * 逐实例通知兜底。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "cloudwaer.mq", name = "enabled", havingValue = "true")
public class GatewayRouteRefreshMqListener implements ApplicationEventPublisherAware {

	@Autowired
	private DynamicRouteDefinitionLocator routeDefinitionLocator;

	@Autowired
	private MqLogRecorder mqLogRecorder;

	private ApplicationEventPublisher publisher;

	@Override
	public void setApplicationEventPublisher(ApplicationEventPublisher applicationEventPublisher) {
		this.publisher = applicationEventPublisher;
	}

	@RabbitListener(bindings = @QueueBinding(value = @Queue(value = "", durable = "false", autoDelete = "true"),
			exchange = @Exchange(name = CommonConstants.MQ_GATEWAY_ROUTE_REFRESH_EXCHANGE, type = ExchangeTypes.FANOUT,
					durable = "true"),
			key = ""))
	public void onRouteRefresh(String message) {
		long start = System.currentTimeMillis();
		log.info("[GatewayRouteMq] 收到路由刷新事件，失效缓存并重载动态路由");
		try {
			// 先失效定位器本地缓存，否则刷新事件落在缓存窗口内会重载旧路由
			routeDefinitionLocator.invalidateCache();
			publisher.publishEvent(new RefreshRoutesEvent(this));
			mqLogRecorder.recordConsume(CommonConstants.MQ_GATEWAY_ROUTE_REFRESH_EXCHANGE, message, true, null,
					"gateway-route-refresh", (int) (System.currentTimeMillis() - start));
		}
		catch (Exception e) {
			mqLogRecorder.recordConsume(CommonConstants.MQ_GATEWAY_ROUTE_REFRESH_EXCHANGE, message, false,
					e.getMessage(), "gateway-route-refresh", (int) (System.currentTimeMillis() - start));
			throw e;
		}
	}

}
