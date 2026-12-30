package com.cloudwaer.mq.serve.controller;

import com.cloudwaer.common.mq.log.MqLogRecorder;
import com.cloudwaer.mq.serve.entity.SysMqConfig;
import com.cloudwaer.mq.serve.service.SysMqConfigService;
import com.cloudwaer.common.core.annotation.RequireLogin;
import com.cloudwaer.common.core.result.Result;
import com.cloudwaer.common.core.result.ResultCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;

/**
 * MQ 代理控制器：将 /mq/api/** 转发到「激活配置」的 RabbitMQ Management API。 只允许转发 /api/ 开头的路径，Basic
 * 认证取自激活配置，前端不接触凭证。统一返回 {@link Result} 信封。
 *
 * @author cloudwaer
 */
@Slf4j
@RestController
@RequestMapping("/mq")
@Tag(name = "MQ 代理", description = "按激活配置代理 RabbitMQ Management API")
public class MqProxyController {

	private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
		.version(HttpClient.Version.HTTP_1_1)
		.connectTimeout(Duration.ofSeconds(5))
		.build();

	@Autowired
	private SysMqConfigService mqConfigService;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private MqLogRecorder mqLogRecorder;

	/**
	 * 代理转发（GET/POST/PUT/DELETE 等，路径须以 /api 开头）
	 */
	@RequireLogin
	@RequestMapping(value = { "/api", "/api/**" })
	@Operation(summary = "代理 RabbitMQ Management API", description = "按激活的 MQ 配置转发 /api/** 请求")
	public Result<Object> proxy(HttpServletRequest request) throws IOException {
		String uri = request.getRequestURI();
		int idx = uri.indexOf("/api");
		if (idx < 0) {
			return mqFail("非法代理路径");
		}
		String rabbitPath = uri.substring(idx);
		// 仅放行 Management API 命名空间，防止越权到其他 HTTP 端点
		if (!(rabbitPath.equals("/api") || rabbitPath.startsWith("/api/"))) {
			return mqFail("仅允许代理 /api/** 路径");
		}

		SysMqConfig config = mqConfigService.getActiveConfig();
		if (config == null) {
			return mqFail("未配置激活的 MQ 连接，请先在「MQ 配置」中激活一条配置");
		}

		String queryString = request.getQueryString();
		String target = baseOf(config) + rabbitPath
				+ (queryString == null || queryString.isEmpty() ? "" : "?" + queryString);

		byte[] bodyBytes = request.getInputStream().readAllBytes();
		return send(config, request.getMethod(), target, request.getContentType(), bodyBytes);
	}

	/**
	 * 发布消息（专用端点：默认交换机名为空会导致路径出现「//」，经 vite 代理会被折叠成「/」， 故由服务端拼接 Management URL，前端只传结构化字段）。
	 */
	@RequireLogin
	@PostMapping("/publish")
	@Operation(summary = "发布消息到交换机", description = "exchange 传空串表示默认交换机")
	public Result<Object> publish(@RequestBody Map<String, Object> payload) throws IOException {
		String vhost = payload.get("vhost") != null ? String.valueOf(payload.get("vhost")) : "/";
		Object exchangeObj = payload.get("exchange");
		String exchange = exchangeObj == null ? "" : String.valueOf(exchangeObj);
		Object publishBody = payload.get("publishBody");
		if (publishBody == null) {
			return Result.fail(ResultCode.PARAM_ERROR, "publishBody 不能为空");
		}

		SysMqConfig config = mqConfigService.getActiveConfig();
		if (config == null) {
			return mqFail("未配置激活的 MQ 连接，请先在「MQ 配置」中激活一条配置");
		}

		String target = baseOf(config) + "/api/exchanges/" + enc(vhost) + "/" + enc(exchange) + "/publish";
		byte[] bodyBytes = objectMapper.writeValueAsBytes(publishBody);
		long start = System.currentTimeMillis();
		Result<Object> result = send(config, "POST", target, MediaType.APPLICATION_JSON_VALUE, bodyBytes);
		// 发送流水（mq_message_log）：UI 发布消息记 send 日志
		boolean ok = result.getCode() == 200;
		mqLogRecorder.recordSend(exchange.isBlank() ? "(default-exchange)" : exchange, null,
				String.valueOf(publishBody), ok, ok ? null : result.getMessage(),
				(int) (System.currentTimeMillis() - start));
		return result;
	}

	// ---------- private ----------

	private String baseOf(SysMqConfig config) {
		String base = config.getManagementUrl().trim();
		if (!base.startsWith("http://") && !base.startsWith("https://")) {
			base = "http://" + base;
		}
		while (base.endsWith("/")) {
			base = base.substring(0, base.length() - 1);
		}
		return base;
	}

	private String enc(String segment) {
		return URLEncoder.encode(segment, StandardCharsets.UTF_8).replace("+", "%20");
	}

	private Result<Object> send(SysMqConfig config, String method, String target, String contentType,
			byte[] bodyBytes) {
		HttpRequest.Builder builder = HttpRequest.newBuilder()
			.uri(URI.create(target))
			.timeout(Duration.ofSeconds(30))
			.header("Authorization", basicAuth(config.getUsername(), config.getPassword()))
			.method(method, bodyBytes.length > 0 ? HttpRequest.BodyPublishers.ofByteArray(bodyBytes)
					: HttpRequest.BodyPublishers.noBody());

		if (contentType != null && !contentType.isBlank()) {
			builder.header("Content-Type", contentType);
		}
		else if (bodyBytes.length > 0) {
			builder.header("Content-Type", MediaType.APPLICATION_JSON_VALUE);
		}

		try {
			HttpResponse<String> resp = HTTP_CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofString());
			if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
				return Result.success(parseBody(resp.body()));
			}
			return mqFail("MQ 返回 HTTP " + resp.statusCode() + "：" + extractRemoteError(resp.body()));
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return mqFail("MQ 请求被中断：" + e.getMessage());
		}
		catch (IOException e) {
			log.warn("MQ 代理请求失败: {} {}", method, target, e);
			return mqFail("无法连接 MQ（" + baseOf(config) + "）：" + e.getMessage());
		}
	}

	private Result<Object> mqFail(String message) {
		return Result.fail(ResultCode.MQ_ERROR, message);
	}

	/**
	 * RabbitMQ 响应体 → Result.data（空体转 null，非法 JSON 保留原文）
	 */
	private Object parseBody(String body) {
		if (body == null || body.isBlank()) {
			return null;
		}
		try {
			return objectMapper.readValue(body, Object.class);
		}
		catch (IOException e) {
			return body;
		}
	}

	private String extractRemoteError(String body) {
		if (body == null || body.isBlank()) {
			return "无响应体";
		}
		for (String key : new String[] { "error", "reason", "message" }) {
			int idx = body.indexOf("\"" + key + "\"");
			if (idx >= 0) {
				int colon = body.indexOf(':', idx);
				int start = body.indexOf('"', colon + 1);
				int end = start >= 0 ? body.indexOf('"', start + 1) : -1;
				if (start >= 0 && end > start) {
					return body.substring(start + 1, end);
				}
			}
		}
		return body.length() > 200 ? body.substring(0, 200) : body;
	}

	private String basicAuth(String username, String password) {
		String raw = (username == null ? "" : username) + ":" + (password == null ? "" : password);
		return "Basic " + Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
	}

}
