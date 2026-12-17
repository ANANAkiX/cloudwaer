package com.cloudwaer.common.idempotence.aspect;

import com.cloudwaer.common.core.util.RedisUtil;
import com.cloudwaer.common.idempotence.annotation.Idempotent;
import com.cloudwaer.common.idempotence.config.IdempotenceProperties;
import com.cloudwaer.common.idempotence.exception.IdempotentException;
import com.cloudwaer.common.idempotence.service.IdempotenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

import java.lang.reflect.Method;

/**
 * {@link Idempotent} 切面：Redis SET NX 占位，窗口内同 key 只执行一次。
 *
 * <p>
 * 业务异常时删除占位键，允许窗口内重试。Redis 不可用时按 {@link Idempotent#failPolicy()} 放行或拒绝。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
@Aspect
@RequiredArgsConstructor
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class IdempotentAspect {

	private final RedisUtil redisUtil;

	private final IdempotenceService idempotenceService;

	private final IdempotenceProperties properties;

	@Around("@annotation(idempotent)")
	public Object around(ProceedingJoinPoint pjp, Idempotent idempotent) throws Throwable {
		if (!properties.isEnabled() || !idempotent.enabled()) {
			return pjp.proceed();
		}
		MethodSignature signature = (MethodSignature) pjp.getSignature();
		Method method = signature.getMethod();

		if (redisUtil == null || !redisUtil.isAvailable()) {
			if (idempotent.failPolicy() == Idempotent.FailPolicy.CLOSED) {
				throw new IdempotentException("幂等校验暂不可用，请稍后重试");
			}
			log.warn("@Idempotent Redis 不可用，放行: {}.{}", method.getDeclaringClass().getSimpleName(), method.getName());
			return pjp.proceed();
		}

		String key = idempotenceService.buildKey(method, pjp.getArgs(), idempotent);
		if (key == null) {
			log.warn("@Idempotent 无法解析幂等键，放行: {}.{}", method.getDeclaringClass().getSimpleName(), method.getName());
			return pjp.proceed();
		}

		if (idempotent.mode() == Idempotent.Mode.RETURN_CACHE) {
			Object cached = idempotenceService.readCachedResult(key, method.getGenericReturnType());
			if (cached != null) {
				log.info("@Idempotent 命中结果缓存: key={}", key);
				return cached;
			}
		}

		Boolean acquired = idempotenceService.tryAcquire(key, idempotent.ttl());
		if (acquired == null) {
			if (idempotent.failPolicy() == Idempotent.FailPolicy.CLOSED) {
				throw new IdempotentException("幂等校验暂不可用，请稍后重试");
			}
			log.warn("@Idempotent Redis 占位异常，放行: key={}", key);
			return pjp.proceed();
		}
		if (!acquired) {
			if (idempotent.mode() == Idempotent.Mode.RETURN_CACHE) {
				Object cached = idempotenceService.readCachedResult(key, method.getGenericReturnType());
				if (cached != null) {
					log.info("@Idempotent 命中结果缓存: key={}", key);
					return cached;
				}
			}
			throw new IdempotentException(idempotent.message());
		}

		try {
			Object result = pjp.proceed();
			if (idempotent.mode() == Idempotent.Mode.RETURN_CACHE && result != null) {
				idempotenceService.storeResult(key, result, idempotent.ttl());
			}
			return result;
		}
		catch (Throwable ex) {
			idempotenceService.release(key);
			throw ex;
		}
	}

}
