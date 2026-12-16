package com.cloudwaer.admin.serve.config;

import org.apache.tomcat.util.buf.EncodedSolidusHandling;
import org.springframework.boot.web.embedded.tomcat.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 放行请求路径中的编码斜杠（%2F）。
 *
 * <p>
 * RabbitMQ Management API 的默认 vhost {@code /} 必须编码为 {@code %2F} 写进路径 （如
 * {@code /api/queues/%2F/mq-test}），Tomcat 默认 reject 会在进入 Spring 前直接 400。 这里改为
 * pass-through：Tomcat 原样放行，代理层 {@code getRequestURI()} 保持 {@code %2F} 不解码，转发给 RabbitMQ
 * 后由其还原为 vhost {@code /}。
 * </p>
 *
 * @author cloudwaer
 */
@Configuration
public class TomcatEncodedSolidusConfig {

	@Bean
	public WebServerFactoryCustomizer<TomcatServletWebServerFactory> encodedSolidusPassThroughCustomizer() {
		return factory -> factory.addConnectorCustomizers(
				connector -> connector.setEncodedSolidusHandling(EncodedSolidusHandling.PASS_THROUGH.getValue()));
	}

}
