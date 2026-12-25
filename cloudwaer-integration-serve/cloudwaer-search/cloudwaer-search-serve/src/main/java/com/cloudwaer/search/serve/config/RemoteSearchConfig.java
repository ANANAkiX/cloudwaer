package com.cloudwaer.search.serve.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/**
 * 跨服务检索调用的 RestTemplate（按 Nacos 服务名负载均衡）。
 *
 * @author cloudwaer
 */
@Configuration
public class RemoteSearchConfig {

	@Bean
	@LoadBalanced
	public RestTemplate searchRestTemplate() {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(3000);
		factory.setReadTimeout(5000);
		return new RestTemplate(factory);
	}

}
