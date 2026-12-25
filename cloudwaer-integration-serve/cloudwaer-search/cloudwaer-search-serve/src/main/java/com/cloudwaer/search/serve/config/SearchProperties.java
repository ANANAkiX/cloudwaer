package com.cloudwaer.search.serve.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 检索服务配置。
 *
 * @author cloudwaer
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "cloudwaer.search")
public class SearchProperties {

	/** 每组默认返回条数 */
	private int groupLimit = 5;

	/** 单模块超时毫秒 */
	private int moduleTimeoutMs = 1500;

	/** 全局结果缓存秒数，0=关闭 */
	private int cacheTtlSeconds = 30;

	/** keyword 最小长度 */
	private int minKeywordLength = 1;

	/** keyword 最大长度 */
	private int maxKeywordLength = 64;

	/** ES 配置（engine=es 的检索源） */
	private Es es = new Es();

	/** ES 同步任务配置 */
	private Sync sync = new Sync();

	@Data
	public static class Es {

		/** ES 节点地址 */
		private String uris = "http://localhost:9200";

		/** 全局检索索引名 */
		private String index = "global_search";

		/** 是否启用 ES 查询（false 时 engine=es 回退模块 fan-out） */
		private boolean queryEnabled = true;

	}

	@Data
	public static class Sync {

		/** 是否启用定时同步 */
		private boolean enabled = true;

		/** 同步间隔毫秒（默认 5 分钟） */
		private long intervalMs = 300000;

		/** 单源单页导出条数 */
		private int pageSize = 500;

		/** 单源最大导出条数（防失控） */
		private int maxDocsPerSource = 20000;

	}

}
