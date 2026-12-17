package com.cloudwaer.common.idempotence.config;

import com.cloudwaer.common.core.util.RedisUtil;
import com.cloudwaer.common.idempotence.aspect.IdempotentAspect;
import com.cloudwaer.common.idempotence.service.IdempotenceService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * 幂等模块自动配置。
 *
 * <p>
 * 依赖 classpath 上存在 Redis（StringRedisTemplate）与
 * AOP；开关：{@code cloudwaer.idempotence.enabled}（默认 true）。业务侧需引入本模块，{@code @Idempotent}
 * 才会生效。
 * </p>
 *
 * @author cloudwaer
 */
@AutoConfiguration(after = RedisAutoConfiguration.class)
@ConditionalOnClass({ StringRedisTemplate.class, RedisUtil.class })
@EnableConfigurationProperties(IdempotenceProperties.class)
@ConditionalOnProperty(prefix = "cloudwaer.idempotence", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableAspectJAutoProxy(proxyTargetClass = true)
public class IdempotenceAutoConfiguration {

	@Bean
	@ConditionalOnBean(StringRedisTemplate.class)
	@ConditionalOnMissingBean
	public IdempotenceService idempotenceService(RedisUtil redisUtil,
			ObjectProvider<ObjectMapper> objectMapperProvider) {
		return new IdempotenceService(redisUtil, objectMapperProvider);
	}

	@Bean
	@ConditionalOnBean(IdempotenceService.class)
	@ConditionalOnMissingBean
	public IdempotentAspect idempotentAspect(RedisUtil redisUtil, IdempotenceService idempotenceService,
			IdempotenceProperties properties) {
		return new IdempotentAspect(redisUtil, idempotenceService, properties);
	}

}
