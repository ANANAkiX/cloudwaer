package com.cloudwaer.boot;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;

/**
 * 单体模式启动类。
 * <p>
 * 显式 @MapperScan 聚合各业务模块 Mapper：boot 聚合模式下 mybatis-plus 自动扫描只覆盖主类包
 * （com.cloudwaer.boot），其他模块 Mapper 不会被注册（表现为启动报 No qualifying bean of type
 * XxxMapper），须在此显式声明各模块 mapper 包。
 */
@SpringBootApplication
@ComponentScan(basePackages = { "com.cloudwaer", "com.alibaba.csp.sentinel.dashboard" },
		excludeFilters = @ComponentScan.Filter(type = FilterType.REGEX,
				pattern = { "com\\.cloudwaer\\.job\\.serve\\.XxlJobAdminApplication",
						"com\\.alibaba\\.csp\\.sentinel\\.dashboard\\.SentinelApplication" }))
@EnableFeignClients(basePackages = { "com.cloudwaer.admin.api.feign", "com.cloudwaer.job.api.feign" })
@MapperScan(basePackages = { "com.cloudwaer.admin.serve.mapper", "com.cloudwaer.codegen.serve.mapper",
		"com.cloudwaer.blog.serve.mapper", "com.cloudwaer.wiki.serve.mapper", "com.cloudwaer.workflow.serve.mapper",
		"com.cloudwaer.search.serve.mapper", "com.cloudwaer.job.serve.dao", "com.cloudwaer.mq.serve.mapper" })
public class CloudwaerBootApplication {

	public static void main(String[] args) {
		// Sentinel 控制台已内嵌：必须在任何 sentinel-core 触碰（Env 静态初始化 → InitExecutor.doInit）
		// 之前把心跳地址和应用名写进系统属性。否则 SimpleHttpHeartbeatSender 构造时拿到空 dashboard，
		// 或使用默认主类名作为 app，导致机器注册/规则补推匹配失败（SentinelAutoConfiguration 的
		// @PostConstruct 设置太晚）。
		String dashboard = "localhost:" + resolveServerPort(args);
		if (System.getProperty("csp.sentinel.transport.server") == null) {
			System.setProperty("csp.sentinel.transport.server", dashboard);
		}
		if (System.getProperty("csp.sentinel.dashboard.server") == null) {
			System.setProperty("csp.sentinel.dashboard.server", dashboard);
		}
		if (System.getProperty("csp.sentinel.app.name") == null) {
			System.setProperty("csp.sentinel.app.name", resolveAppName(args));
		}
		SpringApplication.run(CloudwaerBootApplication.class, BootFeatureFlags.rewriteArgs(args));
	}

	/** 从启动参数取 server.port（缺省 9999，与 application.yml 一致），供 sentinel 心跳地址使用 */
	private static String resolveServerPort(String[] args) {
		for (int i = 0; i < args.length; i++) {
			String arg = args[i];
			if (arg == null) {
				continue;
			}
			if (arg.startsWith("--server.port=")) {
				return arg.substring("--server.port=".length());
			}
			if ("--server.port".equals(arg) && i + 1 < args.length) {
				return args[i + 1];
			}
		}
		return "9999";
	}

	/** 从启动参数取 spring.application.name（缺省 cloudwaer-boot），供 Sentinel 心跳 app 使用 */
	private static String resolveAppName(String[] args) {
		for (int i = 0; i < args.length; i++) {
			String arg = args[i];
			if (arg == null) {
				continue;
			}
			if (arg.startsWith("--spring.application.name=")) {
				return arg.substring("--spring.application.name=".length());
			}
			if ("--spring.application.name".equals(arg) && i + 1 < args.length) {
				return args[i + 1];
			}
		}
		return "cloudwaer-boot";
	}

}
