package com.cloudwaer.common.log.store.config;

import com.cloudwaer.common.log.LogAutoConfiguration;
import com.cloudwaer.common.log.service.LogSaver;
import com.cloudwaer.common.log.service.impl.Slf4jLogSaver;
import com.cloudwaer.common.log.store.es.EsLogClient;
import com.cloudwaer.common.log.store.saver.CompositeLogSaver;
import com.cloudwaer.common.log.store.saver.DatabaseLogSaver;
import com.cloudwaer.common.log.store.saver.EsLogSaver;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.JdbcTemplateAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * 请求日志存储自动配置（cloudwaer.log-store.enabled=true 时生效）。
 * <p>
 * 在 {@link LogAutoConfiguration} 之前装配：以本配置的 {@link LogSaver} 覆盖 common-log 默认的
 * Slf4jLogSaver（其 Bean 带 @ConditionalOnMissingBean）。业务侧自定义 LogSaver Bean 时仍优先生效。
 * <p>
 * 注意：MySQL/ES 两个内部 saver 不注册为 Bean（它们也实现 LogSaver，会与组合 Bean 争抢注入候选）， 统一在
 * {@link #logSaver} 内联构建，保证容器里 LogSaver 类型只有一个 Bean。
 * <ul>
 * <li>MySQL 落库：classpath 有 JdbcTemplate 且容器存在 JdbcTemplate Bean 时装配</li>
 * <li>ES 写入：按 store 配置装配</li>
 * <li>两者都不可用时回退 Slf4jLogSaver，保证行为不空转</li>
 * </ul>
 */
@AutoConfiguration(before = LogAutoConfiguration.class,
		after = { DataSourceAutoConfiguration.class, JdbcTemplateAutoConfiguration.class })
@EnableConfigurationProperties(LogStoreProperties.class)
@ConditionalOnProperty(prefix = "cloudwaer.log-store", name = "enabled", havingValue = "true")
@ConditionalOnClass(JdbcTemplate.class)
public class LogStoreAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean
	public EsLogClient esLogClient(LogStoreProperties properties) {
		return new EsLogClient(properties.getEs());
	}

	@Bean
	@ConditionalOnMissingBean
	public LogSaver logSaver(ObjectProvider<JdbcTemplate> jdbcTemplateProvider,
			ObjectProvider<EsLogClient> esLogClientProvider, LogStoreProperties properties) {
		String mode = properties.getStore() == null ? "both" : properties.getStore().toLowerCase();
		List<LogSaver> delegates = new ArrayList<>();
		if (!"es".equals(mode)) {
			JdbcTemplate jdbcTemplate = jdbcTemplateProvider.getIfAvailable();
			if (jdbcTemplate != null) {
				delegates.add(new DatabaseLogSaver(jdbcTemplate));
			}
		}
		if (!"mysql".equals(mode)) {
			EsLogClient esLogClient = esLogClientProvider.getIfAvailable();
			if (esLogClient != null) {
				delegates.add(new EsLogSaver(esLogClient));
			}
		}
		if (delegates.isEmpty()) {
			return new Slf4jLogSaver();
		}
		return new CompositeLogSaver(delegates, properties);
	}

}
