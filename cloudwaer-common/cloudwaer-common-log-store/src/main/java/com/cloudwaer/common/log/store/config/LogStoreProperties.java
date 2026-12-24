package com.cloudwaer.common.log.store.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 请求日志存储配置 配置前缀：cloudwaer.log-store
 * <p>
 * 示例： cloudwaer: log-store: enabled: true level: all # all=全部；error=仅 error/exception
 * store: both # both=MySQL+ES 双写；mysql=仅落库；es=仅写 ES es: uris: http://localhost:9200
 * index: request_log
 */
@ConfigurationProperties(prefix = "cloudwaer.log-store")
@Data
public class LogStoreProperties {

	/**
	 * 是否启用日志存储（false 时回退 common-log 默认 slf4j 落地）
	 */
	private boolean enabled = false;

	/**
	 * 采集范围：all=全部请求；error=仅 error/exception 级别
	 */
	private String level = "all";

	/**
	 * 落地方式：both / mysql / es
	 */
	private String store = "both";

	private Es es = new Es();

	@Data
	public static class Es {

		/**
		 * ES 节点地址，逗号分隔
		 */
		private String uris = "http://localhost:9200";

		/**
		 * 索引名
		 */
		private String index = "request_log";

		/**
		 * 认证用户名（留空不启用认证）
		 */
		private String username = "";

		/**
		 * 认证密码
		 */
		private String password = "";

		/**
		 * 连接超时（毫秒）
		 */
		private int connectTimeoutMs = 3000;

		/**
		 * 读超时（毫秒）
		 */
		private int readTimeoutMs = 10000;

	}

}
