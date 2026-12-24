package com.cloudwaer.admin.serve.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudwaer.admin.serve.entity.RequestLog;
import com.cloudwaer.admin.serve.mapper.RequestLogMapper;
import com.cloudwaer.common.core.dto.PageResult;
import com.cloudwaer.common.log.model.LogRecord;
import com.cloudwaer.common.log.store.config.LogStoreProperties;
import com.cloudwaer.common.log.store.es.EsLogClient;
import com.cloudwaer.common.log.store.model.LogQuery;
import com.cloudwaer.common.log.store.model.LogSearchResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 请求日志查询：ES 可用时优先走 ES（覆盖网关等只写 ES 的来源），否则回落 MySQL。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RequestLogService {

	private static final int EXPORT_MAX = 5000;

	private final RequestLogMapper requestLogMapper;

	private final ObjectProvider<EsLogClient> esLogClientProvider;

	private final ObjectProvider<LogStoreProperties> logStorePropertiesProvider;

	public PageResult<RequestLog> page(LogQuery query) {
		EsLogClient es = usableEsClient();
		if (es != null) {
			try {
				LogSearchResult result = es.search(query);
				return new PageResult<>(toEntities(result.getRecords()), result.getTotal(), query.getCurrent(),
						query.getSize());
			}
			catch (Exception e) {
				log.warn("ES 查询失败，回落 MySQL: {}", e.getMessage());
			}
		}
		return mysqlPage(query);
	}

	public List<String> services() {
		EsLogClient es = usableEsClient();
		if (es != null) {
			try {
				return es.services();
			}
			catch (Exception e) {
				log.warn("ES 聚合服务名失败，回落 MySQL: {}", e.getMessage());
			}
		}
		return requestLogMapper
			.selectList(new LambdaQueryWrapper<RequestLog>().select(RequestLog::getService)
				.groupBy(RequestLog::getService)
				.orderByAsc(RequestLog::getService))
			.stream()
			.map(RequestLog::getService)
			.filter(StringUtils::hasText)
			.distinct()
			.collect(Collectors.toList());
	}

	/**
	 * 导出：按当前筛选条件取全量（上限 EXPORT_MAX 条）
	 */
	public List<RequestLog> export(LogQuery query) {
		LogQuery exportQuery = new LogQuery();
		exportQuery.setService(query.getService());
		exportQuery.setLevel(query.getLevel());
		exportQuery.setKeyword(query.getKeyword());
		exportQuery.setStartTime(query.getStartTime());
		exportQuery.setEndTime(query.getEndTime());
		exportQuery.setCurrent(1L);
		exportQuery.setSize((long) EXPORT_MAX);

		EsLogClient es = usableEsClient();
		if (es != null) {
			try {
				return toEntities(es.search(exportQuery).getRecords());
			}
			catch (Exception e) {
				log.warn("ES 导出查询失败，回落 MySQL: {}", e.getMessage());
			}
		}
		LambdaQueryWrapper<RequestLog> wrapper = buildWrapper(query);
		return requestLogMapper.selectList(wrapper);
	}

	private PageResult<RequestLog> mysqlPage(LogQuery query) {
		Page<RequestLog> page = new Page<>(query.getCurrent(), query.getSize());
		IPage<RequestLog> result = requestLogMapper.selectPage(page, buildWrapper(query));
		return new PageResult<>(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize());
	}

	private LambdaQueryWrapper<RequestLog> buildWrapper(LogQuery query) {
		LambdaQueryWrapper<RequestLog> wrapper = new LambdaQueryWrapper<>();
		wrapper.eq(StringUtils.hasText(query.getService()), RequestLog::getService, query.getService())
			.eq(StringUtils.hasText(query.getLevel()), RequestLog::getLevel, query.getLevel())
			.ge(query.getStartTime() != null, RequestLog::getCreateTime,
					query.getStartTime() != null ? new Date(query.getStartTime()) : null)
			.le(query.getEndTime() != null, RequestLog::getCreateTime,
					query.getEndTime() != null ? new Date(query.getEndTime()) : null);
		if (StringUtils.hasText(query.getKeyword())) {
			String kw = "%" + query.getKeyword().trim() + "%";
			wrapper.and(w -> w.like(RequestLog::getIp, kw)
				.or()
				.like(RequestLog::getUri, kw)
				.or()
				.like(RequestLog::getClassName, kw)
				.or()
				.like(RequestLog::getMethodName, kw)
				.or()
				.like(RequestLog::getError, kw));
		}
		wrapper.orderByDesc(RequestLog::getCreateTime);
		return wrapper;
	}

	private EsLogClient usableEsClient() {
		LogStoreProperties properties = logStorePropertiesProvider.getIfAvailable();
		if (properties == null || !properties.isEnabled()) {
			return null;
		}
		String mode = properties.getStore() == null ? "both" : properties.getStore().toLowerCase();
		if ("mysql".equals(mode)) {
			return null;
		}
		return esLogClientProvider.getIfAvailable();
	}

	private static List<RequestLog> toEntities(List<LogRecord> records) {
		return records.stream().map(r -> {
			RequestLog e = new RequestLog();
			e.setService(r.getService());
			e.setIp(r.getIp());
			e.setHttpMethod(r.getHttpMethod());
			e.setUri(r.getUri());
			e.setClassName(r.getClassName());
			e.setMethodName(r.getMethodName());
			e.setSuccess(r.isSuccess());
			e.setLevel(r.getLevel());
			e.setError(r.getError());
			e.setCreateTime(new Date(r.getTimestamp()));
			return e;
		}).collect(Collectors.toList());
	}

}
