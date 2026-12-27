/*
 * Copyright 1999-2018 Alibaba Group Holding Ltd.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.alibaba.csp.sentinel.dashboard;

import com.alibaba.csp.sentinel.init.InitExecutor;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;

/**
 * Sentinel dashboard application.
 *
 * @author Carpenter Lee
 */
@SpringBootApplication(scanBasePackages = { "com.cloudwaer", "com.alibaba.csp.sentinel.dashboard" })
public class SentinelApplication {

	public static void main(String[] args) {
		triggerSentinelInit();
		// 配置文件名独立为 sentinel-console（而非 application）：内嵌进 cloudwaer-boot 时，
		// 依赖 jar 里的 application.properties 会污染 boot 的端口/排除项，改名后用
		// spring.config.name 显式加载，两种部署方式互不影响。
		new SpringApplicationBuilder(SentinelApplication.class).properties("spring.config.name=sentinel-console")
			.run(args);
	}

	private static void triggerSentinelInit() {
		new Thread(() -> InitExecutor.doInit()).start();
	}

}
