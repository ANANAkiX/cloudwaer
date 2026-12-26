package com.cloudwaer.search.serve.job;

import com.cloudwaer.common.job.JobFallback;
import com.cloudwaer.search.api.dto.SearchHitDTO;
import com.cloudwaer.search.api.dto.SearchSourceDTO;
import com.cloudwaer.search.api.spi.ModuleSearchProvider;
import com.cloudwaer.search.serve.client.RemoteSearchClient;
import com.cloudwaer.search.serve.config.SearchProperties;
import com.cloudwaer.search.serve.es.GlobalSearchEsClient;
import com.cloudwaer.search.serve.service.SearchSourceService;
import com.xxl.job.core.handler.annotation.XxlJob;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * engine=es 检索源定时全量同步：模块 export（本地 Bean 优先，否则跨服务）→ ES 按源替换。
 * <p>
 * 默认 5 分钟一轮；单源超过 maxDocsPerSource 截断。 @EnableScheduling 挂在本类上，单体 boot 聚合扫描时同样生效。 已由
 * XXL-JOB 接管（配置 cloudwaer.job.admin-addresses）时 @Scheduled 入口自动跳过。
 *
 * @author cloudwaer
 */
@Slf4j
@Component
@EnableScheduling
@RequiredArgsConstructor
public class SearchSyncJob {

	private final SearchSourceService searchSourceService;

	private final SearchProperties searchProperties;

	private final GlobalSearchEsClient esClient;

	private final RemoteSearchClient remoteSearchClient;

	private final ObjectProvider<ModuleSearchProvider> providerProvider;

	private final JobFallback jobFallback;

	/**
	 * XXL-JOB 调度入口（调度中心任务配置 JobHandler=searchEsSyncHandler）
	 */
	@XxlJob("searchEsSyncHandler")
	public void syncByJob() {
		doSync();
	}

	@Scheduled(initialDelayString = "${cloudwaer.search.sync.initial-delay-ms:20000}",
			fixedDelayString = "${cloudwaer.search.sync.interval-ms:300000}")
	public void sync() {
		// 调度中心可用时让位给 XXL-JOB；不可用（未配置/挂了）时本地兜底
		jobFallback.run("searchEsSync", 600, this::doSync);
	}

	private void doSync() {
		if (!searchProperties.getSync().isEnabled()) {
			return;
		}
		List<SearchSourceDTO> sources = searchSourceService.listEnabled()
			.stream()
			.filter(s -> "es".equalsIgnoreCase(s.getEngine()))
			.collect(Collectors.toList());
		if (sources.isEmpty()) {
			return;
		}
		Map<String, ModuleSearchProvider> providerMap = providerProvider.orderedStream()
			.collect(Collectors.toMap(ModuleSearchProvider::getModule, p -> p, (a, b) -> a));
		log.info("search es sync start: {} sources", sources.size());
		int ok = 0;
		int fail = 0;
		for (SearchSourceDTO source : sources) {
			try {
				syncSource(source, providerMap.get(source.getModule()));
				ok++;
			}
			catch (Exception e) {
				fail++;
				log.warn("search es sync failed: {} - {}", source.getSourceKey(), e.getMessage());
			}
		}
		log.info("search es sync done: ok={}, fail={}", ok, fail);
	}

	private void syncSource(SearchSourceDTO source, ModuleSearchProvider local) throws Exception {
		int pageSize = Math.max(1, searchProperties.getSync().getPageSize());
		int max = searchProperties.getSync().getMaxDocsPerSource();
		int offset = 0;
		boolean firstPage = true;
		while (offset < max) {
			List<SearchHitDTO> hits = local != null ? local.export(source.getSourceKey(), offset, pageSize)
					: remoteSearchClient.export(source, offset, pageSize);
			if (firstPage) {
				// 首页前整源清空，避免已删除文档残留；后续页只追加
				esClient.deleteSource(source.getSourceKey());
				firstPage = false;
			}
			if (hits == null || hits.isEmpty()) {
				break;
			}
			esClient.bulkIndex(hits);
			offset += hits.size();
			if (hits.size() < pageSize) {
				break;
			}
		}
		log.debug("search es sync source done: {} ({} docs)", source.getSourceKey(), offset);
	}

}
