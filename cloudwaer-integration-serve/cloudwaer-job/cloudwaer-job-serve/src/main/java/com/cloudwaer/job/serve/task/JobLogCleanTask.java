package com.cloudwaer.job.serve.task;

import com.cloudwaer.common.job.JobFallback;
import com.cloudwaer.job.serve.dao.XxlJobLogDao;
import com.xxl.job.core.handler.annotation.XxlJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Calendar;
import java.util.Date;
import java.util.List;

/**
 * 调度执行日志（job_log）清理任务。
 *
 * <p>
 * 调度中心自己就是本任务的宿主，故同时提供两种入口：XXL-JOB 控制台可手动触发
 * （{@code jobLogCleanHandler}），也会按 cron 本地执行；本地执行同样受 {@link JobFallback}
 * 保护（调度中心不可用时必然走本地）。
 * </p>
 *
 * @author cloudwaer
 */
@Component
@EnableScheduling
public class JobLogCleanTask {

	private static final Logger log = LoggerFactory.getLogger(JobLogCleanTask.class);

	private static final int BATCH_SIZE = 5000;

	private static final int MAX_BATCH = 200;

	private final XxlJobLogDao xxlJobLogDao;

	private final JobFallback jobFallback;

	/** 执行日志保留天数 */
	@Value("${cloudwaer.job.log-retention-days:30}")
	private int retentionDays;

	public JobLogCleanTask(XxlJobLogDao xxlJobLogDao, JobFallback jobFallback) {
		this.xxlJobLogDao = xxlJobLogDao;
		this.jobFallback = jobFallback;
	}

	/**
	 * XXL-JOB 调度入口（控制台任务 JobHandler=jobLogCleanHandler）
	 */
	@XxlJob("jobLogCleanHandler")
	public void cleanByJob() {
		doClean();
	}

	/**
	 * 每天 03:20 执行（调度中心不可用时由本地兜底生效）
	 */
	@Scheduled(cron = "0 20 3 * * ?")
	public void cleanBySchedule() {
		jobFallback.run("jobLogClean", 900, this::doClean);
	}

	private void doClean() {
		Date before = retentionBefore();
		int total = 0;
		for (int i = 0; i < MAX_BATCH; i++) {
			List<Long> ids = xxlJobLogDao.findClearLogIds(0, 0, before, 0, BATCH_SIZE);
			if (ids == null || ids.isEmpty()) {
				break;
			}
			total += xxlJobLogDao.clearLog(ids);
			if (ids.size() < BATCH_SIZE) {
				break;
			}
		}
		log.info("调度执行日志清理完成（保留 {} 天，早于 {}），删除 {} 条", retentionDays, before, total);
	}

	private Date retentionBefore() {
		Calendar calendar = Calendar.getInstance();
		calendar.add(Calendar.DAY_OF_YEAR, -Math.max(1, retentionDays));
		return calendar.getTime();
	}

}
