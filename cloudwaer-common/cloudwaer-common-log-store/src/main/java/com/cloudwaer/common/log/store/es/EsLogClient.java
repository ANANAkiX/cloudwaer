package com.cloudwaer.common.log.store.es;

import com.cloudwaer.common.log.model.LogRecord;
import com.cloudwaer.common.log.store.config.LogStoreProperties;
import com.cloudwaer.common.log.store.model.LogQuery;
import com.cloudwaer.common.log.store.model.LogSearchResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.List;

/**
 * 请求日志 ES 客户端：写入 + 查询。 基于 JDK HttpClient 直连 ES REST API，不引入 ES 专用 SDK，避免版本耦合。
 */
@Slf4j
public class EsLogClient {

	/**
	 * 索引显式映射：timestamp/costMs 必须是 long（gateway 的 JacksonConfig 会把 Long 序列化成字符串，
	 * 动态映射会把首个字符串文档映射成 text，导致排序/范围查询失败；long 类型可自动强转数字字符串）。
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

	private final LogStoreProperties.Es config;

	private final ObjectMapper mapper = new ObjectMapper();

	private final HttpClient httpClient;

	private final String authHeader;

	private volatile boolean indexReady = false;

	public EsLogClient(LogStoreProperties.Es config) {
		this.config = config;
		this.httpClient = HttpClient.newBuilder()
			.connectTimeout(Duration.ofMillis(config.getConnectTimeoutMs()))
			.build();
		if (config.getUsername() != null && !config.getUsername().isEmpty()) {
			String token = config.getUsername() + ":" + (config.getPassword() == null ? "" : config.getPassword());
			this.authHeader = "Basic " + Base64.getEncoder().encodeToString(token.getBytes(StandardCharsets.UTF_8));
		}
		else {
			this.authHeader = null;
		}
	}

	/**
	 * 写入一条日志文档（失败仅记 warn，由调用方决定是否吞掉）
	 */
	public void index(LogRecord r) throws Exception {
		ensureIndex();
		ObjectNode doc = mapper.createObjectNode();
		doc.put("timestamp", r.getTimestamp());
		doc.put("service", nullToEmpty(r.getService()));
		doc.put("ip", nullToEmpty(r.getIp()));
		doc.put("httpMethod", nullToEmpty(r.getHttpMethod()));
		doc.put("uri", nullToEmpty(r.getUri()));
		doc.put("className", nullToEmpty(r.getClassName()));
		doc.put("methodName", nullToEmpty(r.getMethodName()));
		doc.put("success", r.isSuccess());
		doc.put("level", nullToEmpty(r.getLevel()));
		doc.put("error", nullToEmpty(r.getError()));
		String body = mapper.writeValueAsString(doc);
		post("/" + config.getIndex() + "/_doc", body);
	}

	/**
	 * 条件搜索（按 timestamp 倒序）
	 */
	public LogSearchResult search(LogQuery q) throws Exception {
		ensureIndex();
		ObjectNode root = mapper.createObjectNode();
		root.put("from", Math.max(0, (q.getCurrent() - 1) * q.getSize()));
		root.put("size", q.getSize());
		root.put("track_total_hits", true);

		ArrayNode sort = root.putArray("sort");
		ObjectNode sortItem = sort.addObject();
		sortItem.putObject("timestamp").put("order", "desc");

		ObjectNode bool = root.putObject("query").putObject("bool");
		ArrayNode filter = bool.putArray("filter");
		if (notBlank(q.getService())) {
			filter.addObject().putObject("term").put("service", q.getService());
		}
		if (notBlank(q.getLevel())) {
			filter.addObject().putObject("term").put("level", q.getLevel());
		}
		if (q.getStartTime() != null || q.getEndTime() != null) {
			ObjectNode range = filter.addObject().putObject("range").putObject("timestamp");
			if (q.getStartTime() != null) {
				range.put("gte", q.getStartTime());
			}
			if (q.getEndTime() != null) {
				range.put("lte", q.getEndTime());
			}
		}
		if (notBlank(q.getKeyword())) {
			ObjectNode multiMatch = bool.putArray("must").addObject().putObject("multi_match");
			multiMatch.put("query", q.getKeyword());
			ArrayNode fields = multiMatch.putArray("fields");
			fields.add("ip");
			fields.add("uri");
			fields.add("className");
			fields.add("methodName");
			fields.add("error");
			multiMatch.put("lenient", true);
		}

		String resp = post("/" + config.getIndex() + "/_search", mapper.writeValueAsString(root));
		JsonNode json = mapper.readTree(resp);
		JsonNode hitsWrapper = json.path("hits");
		long total = hitsWrapper.path("total").path("value").asLong(0);
		List<LogRecord> records = new ArrayList<>();
		for (JsonNode hit : hitsWrapper.path("hits")) {
			records.add(toRecord(hit.path("_source")));
		}
		return new LogSearchResult(records, total);
	}

	/**
	 * 去重的服务名列表（terms 聚合）
	 */
	public List<String> services() throws Exception {
		ObjectNode root = mapper.createObjectNode();
		root.put("size", 0);
		ObjectNode agg = root.putObject("aggs").putObject("services").putObject("terms");
		agg.put("field", "service");
		agg.put("size", 100);
		String resp = post("/" + config.getIndex() + "/_search", mapper.writeValueAsString(root));
		JsonNode json = mapper.readTree(resp);
		List<String> list = new ArrayList<>();
		for (JsonNode bucket : json.path("aggregations").path("services").path("buckets")) {
			String key = bucket.path("key").asText("");
			if (!key.isEmpty()) {
				list.add(key);
			}
		}
		return list;
	}

	private LogRecord toRecord(JsonNode s) {
		LogRecord r = new LogRecord();
		r.setTimestamp(s.path("timestamp").asLong(0));
		r.setService(s.path("service").asText(""));
		r.setIp(s.path("ip").asText(""));
		r.setHttpMethod(s.path("httpMethod").asText(""));
		r.setUri(s.path("uri").asText(""));
		r.setClassName(s.path("className").asText(""));
		r.setMethodName(s.path("methodName").asText(""));
		r.setSuccess(s.path("success").asBoolean(true));
		r.setLevel(s.path("level").asText(""));
		r.setError(s.path("error").asText(""));
		return r;
	}

	/**
	 * 确保索引存在且映射正确（幂等；失败不置位，下次调用重试）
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
				String base = config.getUris().split(",")[0].trim();
				HttpRequest head = authorized(HttpRequest.newBuilder()
					.uri(URI.create(base + "/" + config.getIndex()))
					.timeout(Duration.ofMillis(config.getReadTimeoutMs()))
					.method("HEAD", HttpRequest.BodyPublishers.noBody())).build();
				HttpResponse<Void> resp = httpClient.send(head, HttpResponse.BodyHandlers.discarding());
				if (resp.statusCode() == 404) {
					HttpRequest put = authorized(HttpRequest.newBuilder()
						.uri(URI.create(base + "/" + config.getIndex()))
						.timeout(Duration.ofMillis(config.getReadTimeoutMs()))
						.header("Content-Type", "application/json")
						.PUT(HttpRequest.BodyPublishers.ofString(INDEX_MAPPING, StandardCharsets.UTF_8))).build();
					HttpResponse<String> putResp = httpClient.send(put, HttpResponse.BodyHandlers.ofString());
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
				log.warn("ensureIndex failed (will retry): {}", e.getMessage());
			}
		}
	}

	private HttpRequest.Builder authorized(HttpRequest.Builder builder) {
		if (authHeader != null) {
			builder.header("Authorization", authHeader);
		}
		return builder;
	}

	private String post(String path, String body) throws Exception {
		HttpRequest.Builder builder = HttpRequest.newBuilder()
			.uri(URI.create(config.getUris().split(",")[0].trim() + path))
			.timeout(Duration.ofMillis(config.getReadTimeoutMs()))
			.header("Content-Type", "application/json")
			.POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
		if (authHeader != null) {
			builder.header("Authorization", authHeader);
		}
		HttpResponse<String> resp = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
		if (resp.statusCode() >= 300) {
			throw new IllegalStateException("ES request failed: HTTP " + resp.statusCode() + " " + resp.body());
		}
		return resp.body();
	}

	private static boolean notBlank(String s) {
		return s != null && !s.isBlank();
	}

	private static String nullToEmpty(String s) {
		return s == null ? "" : s;
	}

	/**
	 * 删除早于指定时间的日志（按 timestamp 数值字段范围删除），返回删除条数。
	 * <p>
	 * 供定时任务的日志清理使用；索引不存在时返回 0，不抛异常。
	 * </p>
	 */
	public long deleteBefore(Date before) {
		try {
			ensureIndex();
			ObjectNode root = mapper.createObjectNode();
			root.putObject("query").putObject("range").putObject("timestamp").put("lt", before.getTime());
			String resp = post("/" + config.getIndex() + "/_delete_by_query?conflicts=proceed&refresh=false",
					mapper.writeValueAsString(root));
			long deleted = mapper.readTree(resp).path("deleted").asLong(0);
			log.warn("ES 请求日志清理完成，删除 {} 条（早于 {}）", deleted, before);
			return deleted;
		}
		catch (Exception e) {
			log.error("ES 请求日志清理失败: {}", e.getMessage());
			return 0;
		}
	}

}
