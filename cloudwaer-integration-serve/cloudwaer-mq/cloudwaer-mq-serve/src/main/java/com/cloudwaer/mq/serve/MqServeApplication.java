package com.cloudwaer.mq.serve;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * 消息队列管理服务启动类（微服务模式，独立端口 5009；5008 归 XXL-JOB 控制台）。
 * <p>
 * boot 单体由 CloudwaerBootApplication 内嵌（排除本类无关——组件扫描按包聚合， 本类仅在独立启动时作为 main 使用）。
 */
@SpringBootApplication(scanBasePackages = "com.cloudwaer")
@EnableDiscoveryClient
@MapperScan("com.cloudwaer.mq.serve.mapper")
public class MqServeApplication {

	public static void main(String[] args) {
		SpringApplication.run(MqServeApplication.class, args);
	}

}
