package com.cloudwaer.gateway.filter;

import com.cloudwaer.common.core.result.Result;
import com.cloudwaer.common.core.result.ResultCode;
import com.cloudwaer.common.core.service.GlobalSettingService;
import com.cloudwaer.common.core.util.RedisUtil;
import com.cloudwaer.common.core.util.WebFluxResponseUtil;
import com.cloudwaer.gateway.config.CaptchaProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Slf4j
@Component
@RequiredArgsConstructor
public class CaptchaGlobalFilter implements GlobalFilter, Ordered {

	private static final String LOGIN_PATH = "/auth/login";

	private static final String HEADER_CAPTCHA_ID = "X-Captcha-Id";

	private static final String HEADER_CAPTCHA_CODE = "X-Captcha-Code";

	private static final String CAPTCHA_KEY_PREFIX = "captcha:";

	private final CaptchaProperties props;

	private final RedisUtil redisUtil;

	private final ObjectMapper objectMapper;

	private final GlobalSettingService globalSettingService;

	@Override
	public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
		// 支持全局设置热切换：未覆盖时用 yml 兜底
		if (!globalSettingService.getBool(GlobalSettingService.KEY_CAPTCHA_ENABLED, props.isEnabled())) {
			return chain.filter(exchange);
		}
		ServerHttpRequest request = exchange.getRequest();
		String path = request.getURI().getPath();
		// 仅在登录接口生效
		if (!LOGIN_PATH.equals(path)) {
			return chain.filter(exchange);
		}

		// 允许从 header 或 query 读取
		String captchaId = request.getHeaders().getFirst(HEADER_CAPTCHA_ID);
		String captchaCode = request.getHeaders().getFirst(HEADER_CAPTCHA_CODE);
		if (!StringUtils.hasText(captchaId) || !StringUtils.hasText(captchaCode)) {
			MultiValueMap<String, String> query = request.getQueryParams();
			if (!StringUtils.hasText(captchaId))
				captchaId = query.getFirst("captchaId");
			if (!StringUtils.hasText(captchaCode))
				captchaCode = query.getFirst("captchaCode");
		}

		if (!StringUtils.hasText(captchaId) || !StringUtils.hasText(captchaCode)) {
			return captchaError(exchange, "请输入验证码");
		}

		String key = CAPTCHA_KEY_PREFIX + captchaId;
		String expect = redisUtil.get(key);
		if (!StringUtils.hasText(expect)) {
			return captchaError(exchange, "验证码已过期，请重新获取");
		}

		if (!expect.equalsIgnoreCase(captchaCode)) {
			return captchaError(exchange, "验证码错误");
		}

		// 校验通过后即刻删除，防止重复使用
		try {
			redisUtil.delete(key);
		}
		catch (Exception e) {
			log.debug("Captcha key delete failed: key={}", key, e);
		}
		return chain.filter(exchange);
	}

	private Mono<Void> captchaError(ServerWebExchange exchange, String msg) {
		ServerHttpResponse response = exchange.getResponse();
		Result<?> result = Result.fail(ResultCode.PARAM_ERROR, msg);
		return WebFluxResponseUtil.writeJson(response, HttpStatus.BAD_REQUEST, result, objectMapper);
	}

	@Override
	public int getOrder() {
		// 在 AuthGlobalFilter(-100) 之前执行，保证先校验验证码
		return -200;
	}

}
