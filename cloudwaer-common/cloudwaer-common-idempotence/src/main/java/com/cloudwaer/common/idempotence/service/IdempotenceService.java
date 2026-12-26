package com.cloudwaer.common.idempotence.service;

import com.cloudwaer.common.core.util.RedisUtil;
import com.cloudwaer.common.core.util.SecurityContextUtil;
import com.cloudwaer.common.idempotence.annotation.Idempotent;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.ParserContext;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.StringJoiner;

/**
 * 幂等键解析与 Redis 占位/结果缓存。
 *
 * @author cloudwaer
 */
@Slf4j
@RequiredArgsConstructor
public class IdempotenceService {

	private static final String PROCESSING_VALUE = "P";

	private final RedisUtil redisUtil;

	private final ObjectProvider<ObjectMapper> objectMapperProvider;

	private final ExpressionParser parser = new SpelExpressionParser();

	private final ParameterNameDiscoverer nameDiscoverer = new DefaultParameterNameDiscoverer();

	/**
	 * 解析完整 Redis key：{@code prefix + 业务键}。
	 */
	public String buildKey(Method method, Object[] args, Idempotent annotation) {
		String body;
		String expression = annotation.key();
		if (expression == null || expression.isBlank()) {
			body = defaultKeyBody(method, args);
		}
		else if (expression.contains("#")) {
			body = evaluate(expression, method, args);
		}
		else {
			body = expression;
		}
		if (body == null || body.isBlank()) {
			return null;
		}
		String prefix = annotation.prefix();
		if (prefix == null || prefix.isBlank()) {
			prefix = "cloudwaer:idem:";
		}
		return prefix + body;
	}

	/**
	 * 抢占幂等键（SET NX EX）。
	 * @return {@code true}=首次进入；{@code false}=重复；{@code null}=Redis 异常
	 */
	public Boolean tryAcquire(String key, long ttlSeconds) {
		long ttl = ttlSeconds > 0 ? ttlSeconds : 60L;
		return redisUtil.setIfAbsent(key, PROCESSING_VALUE, ttl);
	}

	/**
	 * 业务失败时释放占位，允许窗口内重试。
	 */
	public void release(String key) {
		redisUtil.delete(key);
	}

	/**
	 * 写入首次成功结果（覆盖占位值，续上 TTL）。
	 */
	public void storeResult(String key, Object result, long ttlSeconds) {
		long ttl = ttlSeconds > 0 ? ttlSeconds : 60L;
		try {
			String json = mapper().writeValueAsString(result);
			redisUtil.set(key, json, ttl);
		}
		catch (Exception e) {
			log.warn("写入幂等结果缓存失败: key={}", key, e);
		}
	}

	/**
	 * 读取已缓存的成功结果；无结果或为占位值时返回 null。
	 */
	public Object readCachedResult(String key, Type returnType) {
		String value = redisUtil.get(key);
		if (value == null || PROCESSING_VALUE.equals(value)) {
			return null;
		}
		try {
			if (returnType == String.class) {
				return value;
			}
			return mapper().readValue(value, mapper().getTypeFactory().constructType(returnType));
		}
		catch (Exception e) {
			log.debug("幂等结果反序列化失败: key={}", key, e);
			return null;
		}
	}

	private String evaluate(String expression, Method method, Object[] args) {
		try {
			StandardEvaluationContext context = new StandardEvaluationContext();
			String[] names = nameDiscoverer.getParameterNames(method);
			if (names != null) {
				for (int i = 0; i < names.length; i++) {
					context.setVariable(names[i], args[i]);
				}
			}
			if (args != null) {
				for (int i = 0; i < args.length; i++) {
					context.setVariable("p" + i, args[i]);
					context.setVariable("a" + i, args[i]);
				}
			}
			context.setVariable("auth", resolveAuth());
			// #{...} 走模板解析；裸 #xxx 表达式按标准 SpEL 解析
			Object value = expression.contains("#{")
					? parser.parseExpression(expression, ParserContext.TEMPLATE_EXPRESSION).getValue(context)
					: parser.parseExpression(expression).getValue(context);
			return value == null ? null : String.valueOf(value);
		}
		catch (Exception e) {
			log.warn("解析 @Idempotent SpEL 失败: {}", expression, e);
			return null;
		}
	}

	private String defaultKeyBody(Method method, Object[] args) {
		StringJoiner joiner = new StringJoiner(":");
		joiner.add(method.getDeclaringClass().getSimpleName());
		joiner.add(method.getName());
		String uri = currentRequestTag();
		if (!uri.isEmpty()) {
			joiner.add(uri);
		}
		joiner.add(shortDigest(args));
		Long userId = resolveUserId();
		if (userId != null) {
			joiner.add(String.valueOf(userId));
		}
		return joiner.toString();
	}

	private String currentRequestTag() {
		try {
			ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
			if (attrs == null) {
				return "";
			}
			HttpServletRequest request = attrs.getRequest();
			return request.getMethod() + ":" + request.getRequestURI();
		}
		catch (Exception e) {
			return "";
		}
	}

	private String shortDigest(Object[] args) {
		StringJoiner joiner = new StringJoiner("|");
		if (args != null) {
			for (Object arg : args) {
				joiner.add(arg == null ? "null" : String.valueOf(arg));
			}
		}
		String raw = joiner.toString();
		if (raw.isEmpty()) {
			return "noargs";
		}
		try {
			MessageDigest md = MessageDigest.getInstance("MD5");
			byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
			StringBuilder sb = new StringBuilder(16);
			for (int i = 0; i < 8; i++) {
				sb.append(String.format("%02x", digest[i]));
			}
			return sb.toString();
		}
		catch (Exception e) {
			return Integer.toHexString(raw.hashCode());
		}
	}

	private Long resolveUserId() {
		try {
			return SecurityContextUtil.getCurrentUserId();
		}
		catch (Exception e) {
			return null;
		}
	}

	private AuthContext resolveAuth() {
		AuthContext auth = new AuthContext();
		try {
			auth.setUserId(SecurityContextUtil.getCurrentUserId());
			auth.setUsername(SecurityContextUtil.getCurrentUsername());
			auth.setRoleId(SecurityContextUtil.getCurrentRoleId());
		}
		catch (Exception e) {
			log.debug("解析登录上下文失败: {}", e.getMessage());
		}
		return auth;
	}

	private ObjectMapper mapper() {
		return objectMapperProvider.getIfAvailable(ObjectMapper::new);
	}

	/**
	 * SpEL {@code #auth.*} 上下文。
	 */
	public static class AuthContext {

		private Long userId;

		private String username;

		private Long roleId;

		public Long getUserId() {
			return userId;
		}

		public void setUserId(Long userId) {
			this.userId = userId;
		}

		public String getUsername() {
			return username;
		}

		public void setUsername(String username) {
			this.username = username;
		}

		public Long getRoleId() {
			return roleId;
		}

		public void setRoleId(Long roleId) {
			this.roleId = roleId;
		}

	}

}
