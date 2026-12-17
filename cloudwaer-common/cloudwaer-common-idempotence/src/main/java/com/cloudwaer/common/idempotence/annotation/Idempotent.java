package com.cloudwaer.common.idempotence.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口幂等注解。标注在 Controller / Service 方法上，保证同一业务键在窗口期内只成功执行一次。
 *
 * <p>
 * 需引入 {@code cloudwaer-common-idempotence} 才会生效（切面在本模块）。不引入时仅作标记，无副作用。
 * </p>
 *
 * <pre>
 * &#64;Idempotent(key = "#orderNo", prefix = "order:create", ttl = 60)
 * public Result createOrder(String orderNo) { ... }
 * </pre>
 *
 * @author cloudwaer
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Idempotent {

	/**
	 * 业务幂等键。为空时使用「类名:方法名:请求URI:参数摘要:用户」。
	 *
	 * <p>
	 * 含 {@code #{...}} 时按 SpEL 解析，如 {@code #orderNo}、{@code #p0}、{@code #auth.username}。
	 * </p>
	 */
	String key() default "";

	/**
	 * Redis key 前缀，默认 {@code cloudwaer:idem:}。
	 */
	String prefix() default "cloudwaer:idem:";

	/**
	 * 幂等窗口（秒），窗口内同 key 视为重复请求。
	 */
	long ttl() default 60L;

	/**
	 * 重复请求时的提示文案。
	 */
	String message() default "请勿重复提交";

	/**
	 * 重复请求处理模式。
	 */
	Mode mode() default Mode.REJECT;

	/**
	 * Redis 不可用或执行异常时的策略。
	 */
	FailPolicy failPolicy() default FailPolicy.OPEN;

	/**
	 * 是否启用本注解（便于代码级开关）。
	 */
	boolean enabled() default true;

	/**
	 * 重复请求处理模式。
	 */
	enum Mode {

		/**
		 * 直接拒绝，抛出幂等异常。
		 */
		REJECT,

		/**
		 * 返回首次成功执行的缓存结果；尚无结果（并发中）时仍拒绝。
		 */
		RETURN_CACHE

	}

	/**
	 * Redis 故障时的策略。
	 */
	enum FailPolicy {

		/**
		 * 放行业务（可用性优先）。
		 */
		OPEN,

		/**
		 * 拒绝请求（一致性优先）。
		 */
		CLOSED

	}

}
