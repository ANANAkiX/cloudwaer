package com.cloudwaer.gateway.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * 网关请求日志过滤器：采集经网关的请求，异步写 ES（request_log）。
 * <p>
 * 网关为 WebFlux 且无数据源，不能复用 common-log 的 Servlet 切面与 MySQL 落库， 故独立实现；配置前缀与
 * cloudwaer-common-log-store 保持一致（cloudwaer.log-store.*）。
 */
@Slf4j
@Component
public class RequestLogGlobalFilter implements GlobalFilter, Ordered {

	private static final String LEVEL_DEBUG = "debug";

	private static final String LEVEL_INFO = "info";

	private static final String LEVEL_ERROR = "error";

	private static final String LEVEL_EXCEPTION = "exception";

	@Value("${cloudwaer.log-store.enabled:false}")
	private boolean enabled;

	@Value("${cloudwaer.log-store.level:all}")
	private String level;

	@Value("${cloudwaer.log-store.es.uris:http://localhost:9200}")
	private String esUris;

	@Value("${cloudwaer.log-store.es.index:request_log}")
	private String esIndex;

	@Value("${cloudwaer.log-store.es.username:}")
	private String esUsername;

	@Value("${cloudwaer.log-store.es.password:}")
	private String esPassword;

	@Autowired(required = false)
	private ObjectMapper objectMapper;

	private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "gateway-req-log");
		t.setDaemon(true);
		return t;
	});

	private volatile HttpClient httpClient;

	/**
	 * 索引显式映射：与 cloudwaer-common-log-store 保持一致。 Long 经公共 JacksonConfig 序列化为字符串，
	 * 动态映射会把首个文档的 timestamp 映射成 text 导致排序失败；long 类型可自动强转数字字符串。
	 */
	private static final String INDEX_MAPPING = """
			{"mappings":{"properties":{
			  "timestamp":{"type":"long"},
			  "costMs":{"type":"long"},
			  "service":{"type":"keyword"},
			  "level":{"type":"keyword"},
			  "success":{"type":"boolean"},
			  "httpMethod":{"type":"keyword"},
			  "ip":{"type":"text"},
			  "uri":{"type":"text"},
			  "className":{"type":"text"},
			  "methodName":{"type":"text"},
			  "error":{"type":"text"}
			}}}""";

	private volatile boolean indexReady = false;

	@Override
	public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
		if (!enabled) {
			return chain.filter(exchange);
		}
		ServerHttpRequest request = exchange.getRequest();
		String path = request.getURI().getPath();
		if (path.startsWith("/actuator")) {
			return chain.filter(exchange);
		}
		long start = System.currentTimeMillis();
		String httpMethod = request.getMethod().name();
		String ip = resolveIp(request);

		return chain.filter(exchange).doOnError(throwable -> {
			save(path, httpMethod, ip, null, System.currentTimeMillis() - start, throwable);
		}).doFinally(signal -> {
			int statusCode = exchange.getResponse().getStatusCode() == null ? 0
					: exchange.getResponse().getStatusCode().value();
			save(path, httpMethod, ip, statusCode, System.currentTimeMillis() - start, null);
		});
	}

	private void save(String path, String httpMethod, String ip, Integer statusCode, long costMs, Throwable error) {
		try {
			String recordLevel;
			boolean success = true;
			String errMsg = "";
			if (error != null) {
				success = false;
				recordLevel = LEVEL_EXCEPTION;
				errMsg = error.getClass().getSimpleName() + ":"
						+ (error.getMessage() == null ? "" : error.getMessage());
			}
			else if (statusCode != null && statusCode >= 400) {
				success = false;
				recordLevel = LEVEL_ERROR;
				errMsg = "HTTP " + statusCode;
			}
			else if ("GET".equalsIgnoreCase(httpMethod)) {
				recordLevel = LEVEL_DEBUG;
			}
			else {
				recordLevel = LEVEL_INFO;
			}
			// 网关只记 error/exception：成功请求由实际服务的切面记录（类名/方法名更精确），
			// 网关仅保留入口层失败（404/502/转发异常）——这些是切面看不到的
			if (!(LEVEL_ERROR.equals(recordLevel) || LEVEL_EXCEPTION.equals(recordLevel))) {
				return;
			}

			Map<String, Object> doc = new HashMap<>();
			doc.put("timestamp", System.currentTimeMillis());
			doc.put("service", "cloudwaer-gateway");
			doc.put("ip", ip == null ? "" : ip);
			doc.put("httpMethod", httpMethod);
			doc.put("uri", path);
			doc.put("className", "GatewayFilter");
			doc.put("methodName", httpMethod + " " + path);
			doc.put("success", success);
			doc.put("level", recordLevel);
			doc.put("error", errMsg.replaceAll("\r|\n", " "));
			doc.put("costMs", costMs);

			log.info(
					"REQ_LOG | service=cloudwaer-gateway | ip={} | method={} | uri={} | level={} | status={} | cost={}ms | err={}",
					ip, httpMethod, path, recordLevel, statusCode, costMs, errMsg);

			executor.execute(() -> index(doc));
		}
		catch (Exception e) {
			log.warn("gateway request log save failed: {}", e.getMessage());
		}
	}

	private void index(Map<String, Object> doc) {
		try {
			ensureIndex();
			ObjectMapper mapper = this.objectMapper != null ? this.objectMapper : new ObjectMapper();
			String body = mapper.writeValueAsString(doc);
			HttpRequest.Builder builder = HttpRequest.newBuilder()
				.uri(URI.create(esUris.split(",")[0].trim() + "/" + esIndex + "/_doc"))
				.timeout(Duration.ofSeconds(5))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
			if (StringUtils.hasText(esUsername)) {
				String token = esUsername + ":" + (esPassword == null ? "" : esPassword);
				builder.header("Authorization",
						"Basic " + Base64.getEncoder().encodeToString(token.getBytes(StandardCharsets.UTF_8)));
			}
			getHttpClient().send(builder.build(), HttpResponse.BodyHandlers.ofString());
		}
		catch (Exception e) {
			log.warn("gateway ES index failed: {}", e.getMessage());
		}
	}

	private HttpClient getHttpClient() {
		if (httpClient == null) {
			synchronized (this) {
				if (httpClient == null) {
					httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
				}
			}
		}
		return httpClient;
	}

	/**
	 * 确保索引存在且映射正确（幂等；失败不置位，下次重试）
	 */
	private void ensureIndex() {
		if (indexReady) {
			return;
		}
		synchronized (this) {
			if (indexReady) {
				return;
			}
			try {
				String base = esUris.split(",")[0].trim();
				HttpClient client = getHttpClient();
				HttpRequest head = authed(HttpRequest.newBuilder()
					.uri(URI.create(base + "/" + esIndex))
					.timeout(Duration.ofSeconds(5))
					.method("HEAD", HttpRequest.BodyPublishers.noBody())).build();
				HttpResponse<Void> resp = client.send(head, HttpResponse.BodyHandlers.discarding());
				if (resp.statusCode() == 404) {
					HttpRequest put = authed(HttpRequest.newBuilder()
						.uri(URI.create(base + "/" + esIndex))
						.timeout(Duration.ofSeconds(5))
						.header("Content-Type", "application/json")
						.PUT(HttpRequest.BodyPublishers.ofString(INDEX_MAPPING, StandardCharsets.UTF_8))).build();
					HttpResponse<String> putResp = client.send(put, HttpResponse.BodyHandlers.ofString());
					if (putResp.statusCode() >= 300) {
						throw new IllegalStateException("create index failed: HTTP " + putResp.statusCode());
					}
				}
				else if (resp.statusCode() >= 300) {
					throw new IllegalStateException("HEAD index failed: HTTP " + resp.statusCode());
				}
				indexReady = true;
			}
			catch (Exception e) {
				log.warn("gateway ensureIndex failed (will retry): {}", e.getMessage());
			}
		}
	}

	private HttpRequest.Builder authed(HttpRequest.Builder builder) {
		if (StringUtils.hasText(esUsername)) {
			String token = esUsername + ":" + (esPassword == null ? "" : esPassword);
			builder.header("Authorization",
					"Basic " + Base64.getEncoder().encodeToString(token.getBytes(StandardCharsets.UTF_8)));
		}
		return builder;
	}

	private static String resolveIp(ServerHttpRequest request) {
		String[] headers = { "X-Forwarded-For", "X-Real-IP", "Proxy-Client-IP", "WL-Proxy-Client-IP", "HTTP_CLIENT_IP",
				"HTTP_X_FORWARDED_FOR" };
		for (String h : headers) {
			String ip = request.getHeaders().getFirst(h);
			if (StringUtils.hasText(ip) && !"unknown".equalsIgnoreCase(ip)) {
				int idx = ip.indexOf(',');
				return idx > 0 ? ip.substring(0, idx).trim() : ip.trim();
			}
		}
		return request.getRemoteAddress() == null ? "" : request.getRemoteAddress().getAddress().getHostAddress();
	}

	@Override
	public int getOrder() {
		// 在认证过滤器之前记录，保证异常请求也能留痕
		return Ordered.HIGHEST_PRECEDENCE;
	}

	@PreDestroy
	public void shutdown() {
		executor.shutdown();
		try {
			executor.awaitTermination(3, TimeUnit.SECONDS);
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

}
