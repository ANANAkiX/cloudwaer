package com.cloudwaer.search.serve.es;

import com.cloudwaer.search.api.dto.SearchHitDTO;
import com.cloudwaer.search.api.dto.SearchSourceDTO;
import com.cloudwaer.search.serve.config.SearchProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 全局检索 ES 客户端：索引保障、按源同步（delete_by_query + bulk）、关键词检索。
 * <p>
 * 索引文档 = SearchHitDTO 序列化（_id = sourceKey:id），title/snippet/content 参与检索。
 */
@Slf4j
@Component
public class GlobalSearchEsClient {

	private static final String INDEX_MAPPING = """
			{"mappings":{"properties":{
			  "sourceKey":{"type":"keyword"},
			  "module":{"type":"keyword"},
			  "sourceType":{"type":"keyword"},
			  "id":{"type":"keyword"},
			  "title":{"type":"text"},
			  "snippet":{"type":"text"},
			  "content":{"type":"text"},
			  "route":{"type":"keyword","index":false},
			  "icon":{"type":"keyword","index":false},
			  "score":{"type":"float"},
			  "extra":{"type":"object","enabled":true}
			}}}""";

	private final SearchProperties properties;

	private final ObjectMapper mapper = new ObjectMapper();

	private final HttpClient httpClient;

	private volatile boolean indexReady = false;

	public GlobalSearchEsClient(SearchProperties properties) {
		this.properties = properties;
		this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
	}

	/**
	 * 检索 ES：按 sourceKey 集合过滤，多字段匹配，按相关度排序。
	 */
	public List<SearchHitDTO> search(List<String> sourceKeys, String keyword, int size) throws Exception {
		ensureIndex();
		ObjectNode root = mapper.createObjectNode();
		root.put("size", Math.max(1, Math.min(size, 200)));
		root.put("track_total_hits", true);
		ArrayNode sort = root.putArray("sort");
		sort.addObject().putObject("_score").put("order", "desc");

		ObjectNode bool = root.putObject("query").putObject("bool");
		ArrayNode filter = bool.putArray("filter");
		filter.addObject().putObject("terms").set("sourceKey", mapper.valueToTree(sourceKeys));
		ObjectNode multiMatch = bool.putArray("must").addObject().putObject("multi_match");
		multiMatch.put("query", keyword);
		ArrayNode fields = multiMatch.putArray("fields");
		fields.add("title^3");
		fields.add("snippet^2");
		fields.add("content");
		multiMatch.put("lenient", true);

		String resp = post("/" + index() + "/_search", mapper.writeValueAsString(root));
		JsonNode json = mapper.readTree(resp);
		double maxScore = json.path("hits").path("max_score").asDouble(1.0);
		if (maxScore <= 0) {
			maxScore = 1.0;
		}
		List<SearchHitDTO> hits = new ArrayList<>();
		for (JsonNode hit : json.path("hits").path("hits")) {
			SearchHitDTO dto = mapper.treeToValue(hit.path("_source"), SearchHitDTO.class);
			// 归一化到 0~1，与模块 fan-out 的打分口径对齐
			double raw = hit.path("_score").asDouble(0);
			dto.setScore(Math.min(1.0, raw / maxScore));
			hits.add(dto);
		}
		return hits;
	}

	/**
	 * 按源清空（delete_by_query，refresh=true）
	 */
	public void deleteSource(String sourceKey) throws Exception {
		ensureIndex();
		post("/" + index() + "/_delete_by_query?refresh=true",
				"{\"query\":{\"term\":{\"sourceKey\":\"" + sourceKey + "\"}}}");
	}

	/**
	 * 批量写入（_id = sourceKey:id，refresh=true）
	 */
	public void bulkIndex(List<SearchHitDTO> hits) throws Exception {
		ensureIndex();
		if (hits == null || hits.isEmpty()) {
			return;
		}
		StringBuilder bulk = new StringBuilder();
		for (SearchHitDTO hit : hits) {
			ObjectNode action = mapper.createObjectNode();
			ObjectNode doc = action.putObject("index");
			doc.put("_index", index());
			doc.put("_id", hit.getSourceKey() + ":" + hit.getId());
			bulk.append(mapper.writeValueAsString(action)).append('\n');
			bulk.append(mapper.writeValueAsString(hit)).append('\n');
		}
		String resp = post("/_bulk?refresh=true", bulk.toString());
		JsonNode json = mapper.readTree(resp);
		if (json.path("errors").asBoolean(false)) {
			log.warn("bulk index has errors: {}", resp.substring(0, Math.min(500, resp.length())));
		}
	}

	private void ensureIndex() {
		if (indexReady) {
			return;
		}
		synchronized (this) {
			if (indexReady) {
				return;
			}
			try {
				HttpRequest head = HttpRequest.newBuilder()
					.uri(URI.create(base() + "/" + index()))
					.timeout(Duration.ofSeconds(5))
					.method("HEAD", HttpRequest.BodyPublishers.noBody())
					.build();
				HttpResponse<Void> resp = httpClient.send(head, HttpResponse.BodyHandlers.discarding());
				if (resp.statusCode() == 404) {
					HttpRequest put = HttpRequest.newBuilder()
						.uri(URI.create(base() + "/" + index()))
						.timeout(Duration.ofSeconds(5))
						.header("Content-Type", "application/json")
						.PUT(HttpRequest.BodyPublishers.ofString(INDEX_MAPPING, StandardCharsets.UTF_8))
						.build();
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
				log.warn("global_search ensureIndex failed (will retry): {}", e.getMessage());
			}
		}
	}

	private String post(String path, String body) throws Exception {
		HttpRequest request = HttpRequest.newBuilder()
			.uri(URI.create(base() + path))
			.timeout(Duration.ofSeconds(30))
			.header("Content-Type", "application/json")
			.POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
			.build();
		HttpResponse<String> resp = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
		if (resp.statusCode() >= 300) {
			throw new IllegalStateException("ES request failed: HTTP " + resp.statusCode() + " "
					+ (resp.body() == null ? "" : resp.body().substring(0, Math.min(300, resp.body().length()))));
		}
		return resp.body();
	}

	private String base() {
		return properties.getEs().getUris().split(",")[0].trim();
	}

	private String index() {
		return StringUtils.hasText(properties.getEs().getIndex()) ? properties.getEs().getIndex() : "global_search";
	}

}
