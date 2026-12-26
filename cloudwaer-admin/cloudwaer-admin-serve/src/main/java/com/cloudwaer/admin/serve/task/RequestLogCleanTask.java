package com.cloudwaer.admin.serve.task;

import com.cloudwaer.admin.serve.mapper.RequestLogMapper;
import com.cloudwaer.common.job.JobFallback;
import com.cloudwaer.common.log.store.es.EsLogClient;
import com.cloudwaer.common.log.store.config.LogStoreProperties;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Calendar;
import java.util.Date;

/**
 * 请求日志清理任务（MySQL sys_request_log + ES request_log）。
 *
 * <p>
 * 调度中心可用时由 XXL-JOB（{@code requestLogCleanHandler}）驱动；不可用时本地兜底执行， 保证日志不会无限堆积。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
@Component
@EnableScheduling
@RequiredArgsConstructor
public class RequestLogCleanTask {

	private static final int BATCH_SIZE = 5000;

	private static final int MAX_BATCH = 200;

	private final RequestLogMapper requestLogMapper;

	private final ObjectProvider<EsLogClient> esLogClientProvider;

	private final ObjectProvider<LogStoreProperties> logStorePropertiesProvider;

	private final JobFallback jobFallback;

	/** 请求日志保留天数 */
	@Value("${cloudwaer.log-store.retention-days:30}")
	private int retentionDays;

	/**
	 * XXL-JOB 调度入口
	 */
	@XxlJob("requestLogCleanHandler")
	public void cleanByJob() {
		doClean();
	}

	/**
	 * 每天 03:10 本地兜底（调度中心不可用时生效）
	 */
	@Scheduled(cron = "0 10 3 * * ?")
	public void cleanBySchedule() {
		jobFallback.run("requestLogClean", 900, this::doClean);
	}

	private void doClean() {
		Date before = retentionBefore();
		int deletedMysql = cleanMysql(before);
		long deletedEs = cleanEs(before);
		log.info("请求日志清理完成（保留 {} 天，早于 {}）：MySQL {} 条，ES {} 条", retentionDays, before, deletedMysql, deletedEs);
	}

	private int cleanMysql(Date before) {
		int total = 0;
		for (int i = 0; i < MAX_BATCH; i++) {
			int deleted = requestLogMapper.deleteBefore(before, BATCH_SIZE);
			total += deleted;
			if (deleted < BATCH_SIZE) {
				break;
			}
		}
		if (total > 0) {
			log.warn("MySQL 请求日志清理 {} 条", total);
		}
		return total;
	}

	private long cleanEs(Date before) {
		LogStoreProperties properties = logStorePropertiesProvider.getIfAvailable();
		if (properties == null || properties.getStore() == null) {
			return 0;
		}
		String store = properties.getStore();
		if (!"both".equalsIgnoreCase(store) && !"es".equalsIgnoreCase(store)) {
			return 0;
		}
		EsLogClient esLogClient = esLogClientProvider.getIfAvailable();
		if (esLogClient == null) {
			return 0;
		}
		return esLogClient.deleteBefore(before);
	}

	private Date retentionBefore() {
		Calendar calendar = Calendar.getInstance();
		calendar.add(Calendar.DAY_OF_YEAR, -Math.max(1, retentionDays));
		return calendar.getTime();
	}

}
