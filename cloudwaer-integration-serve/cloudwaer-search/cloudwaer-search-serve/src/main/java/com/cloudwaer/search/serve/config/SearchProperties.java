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

}
