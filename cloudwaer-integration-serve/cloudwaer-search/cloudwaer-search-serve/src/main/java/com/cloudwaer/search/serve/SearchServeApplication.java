package com.cloudwaer.search.serve;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * 全局检索服务启动类（微服务独立入口；单体由 cloudwaer-boot 聚合）。
 *
 * @author cloudwaer
 */
@SpringBootApplication(scanBasePackages = "com.cloudwaer")
@EnableDiscoveryClient
@MapperScan("com.cloudwaer.search.serve.mapper")
public class SearchServeApplication {

	public static void main(String[] args) {
		SpringApplication.run(SearchServeApplication.class, args);
	}

}
