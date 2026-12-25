package com.cloudwaer.search.serve.client;

import com.cloudwaer.common.core.result.Result;
import com.cloudwaer.search.api.dto.ExportRequestDTO;
import com.cloudwaer.search.api.dto.ModuleSearchRequestDTO;
import com.cloudwaer.search.api.dto.ModuleSearchResultDTO;
import com.cloudwaer.search.api.dto.SearchHitDTO;
import com.cloudwaer.search.api.dto.SearchSourceDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

/**
 * 跨服务检索客户端：微服务下 search-serve 无本地 ModuleSearchProvider 时， 按检索源 configJson 的
 * owner/feignPath 调用各模块 /{module}/internal/search 接口。
 *
 * @author cloudwaer
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RemoteSearchClient {

	private static final ParameterizedTypeReference<Result<ModuleSearchResultDTO>> SEARCH_TYPE = new ParameterizedTypeReference<>() {
	};

	private static final ParameterizedTypeReference<Result<List<SearchHitDTO>>> EXPORT_TYPE = new ParameterizedTypeReference<>() {
	};

	private final RestTemplate searchRestTemplate;

	private final ObjectMapper objectMapper = new ObjectMapper();

	/**
	 * 调用模块内检索。
	 */
	public ModuleSearchResultDTO search(String module, List<SearchSourceDTO> sources, ModuleSearchRequestDTO request) {
		String url = resolveUrl(module, sources, "search");
		HttpHeaders headers = internalHeaders();
		Result<ModuleSearchResultDTO> result = searchRestTemplate
			.exchange(url, HttpMethod.POST, new HttpEntity<>(request, headers), SEARCH_TYPE)
			.getBody();
		if (result == null || result.getCode() == null || result.getCode() != 200 || result.getData() == null) {
			throw new IllegalStateException(
					"remote search failed: " + url + " -> " + (result == null ? "null body" : result.getMessage()));
		}
		return result.getData();
	}

	/**
	 * 调用模块内全量导出（ES 同步）。
	 */
	public List<SearchHitDTO> export(SearchSourceDTO source, int offset, int limit) {
		String url = resolveUrl(source.getModule(), List.of(source), "export");
		ExportRequestDTO body = new ExportRequestDTO();
		body.setSourceKey(source.getSourceKey());
		body.setOffset(offset);
		body.setLimit(limit);
		HttpHeaders headers = internalHeaders();
		Result<List<SearchHitDTO>> result = searchRestTemplate
			.exchange(url, HttpMethod.POST, new HttpEntity<>(body, headers), EXPORT_TYPE)
			.getBody();
		if (result == null || result.getCode() == null || result.getCode() != 200 || result.getData() == null) {
			throw new IllegalStateException(
					"remote export failed: " + url + " -> " + (result == null ? "null body" : result.getMessage()));
		}
		return result.getData();
	}

	/**
	 * URL = http://{owner}{feignPath}[ /export ]；缺省
	 * owner=cloudwaer-{module}-serve，feignPath=/{module}/internal/search
	 */
	private String resolveUrl(String module, List<SearchSourceDTO> sources, String tail) {
		String owner = null;
		String feignPath = null;
		if (sources != null) {
			for (SearchSourceDTO s : sources) {
				Map<String, Object> ext = parseConfig(s == null ? null : s.getConfigJson());
				if (ext != null) {
					if (owner == null && ext.get("owner") instanceof String o && StringUtils.hasText(o)) {
						owner = o;
					}
					if (feignPath == null && ext.get("feignPath") instanceof String f && StringUtils.hasText(f)) {
						feignPath = f;
					}
				}
				if (owner != null && feignPath != null) {
					break;
				}
			}
		}
		if (!StringUtils.hasText(owner)) {
			owner = "cloudwaer-" + module + "-serve";
		}
		if (!StringUtils.hasText(feignPath)) {
			feignPath = "/" + module + "/internal/search";
		}
		String url = "http://" + owner + feignPath;
		if ("export".equals(tail)) {
			url = url + "/export";
		}
		return url;
	}

	private HttpHeaders internalHeaders() {
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.APPLICATION_JSON);
		headers.set("X-Internal-Call", "true");
		return headers;
	}

	private Map<String, Object> parseConfig(String configJson) {
		if (!StringUtils.hasText(configJson)) {
			return null;
		}
		try {
			return objectMapper.readValue(configJson,
					new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {
					});
		}
		catch (Exception e) {
			log.debug("parse configJson failed: {}", e.getMessage());
			return null;
		}
	}

}
