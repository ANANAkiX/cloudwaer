package com.cloudwaer.job.serve.task;

import com.cloudwaer.common.job.JobFallback;
import com.cloudwaer.job.serve.dao.XxlJobInfoDao;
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
 * 业务侧一次性任务（{@code glue_remark=once-job}）记录清理任务。
 *
 * <p>
 * 待办超时、流程到期这类一次性任务执行完或取消后只会被置为 {@code trigger_status=0}，记录本身永久留着，
 * 业务跑起来会线性增长。这里按保留天数清掉「已停用且超过保留期」的行；未停用（还没到点）的一律不动。
 * </p>
 *
 * <p>
 * 与 {@link JobLogCleanTask} 一致：调度中心自己是宿主，既提供控制台入口（{@code onceJobCleanHandler}），
 * 也按 cron 本地执行，本地执行受 {@link JobFallback} 保护。
 * </p>
 *
 * @author cloudwaer
 */
@Component
@EnableScheduling
public class OnceJobCleanTask {

	private static final Logger log = LoggerFactory.getLogger(OnceJobCleanTask.class);

	private static final int BATCH_SIZE = 500;

	private static final int MAX_BATCH = 50;

	private final XxlJobInfoDao xxlJobInfoDao;

	private final JobFallback jobFallback;

	/** 已停用一次性任务的保留天数 */
	@Value("${cloudwaer.job.once-retention-days:7}")
	private int retentionDays;

	public OnceJobCleanTask(XxlJobInfoDao xxlJobInfoDao, JobFallback jobFallback) {
		this.xxlJobInfoDao = xxlJobInfoDao;
		this.jobFallback = jobFallback;
	}

	/**
	 * XXL-JOB 调度入口（控制台任务 JobHandler=onceJobCleanHandler）
	 */
	@XxlJob("onceJobCleanHandler")
	public void cleanByJob() {
		doClean();
	}

	/**
	 * 每天 03:40 执行（调度中心不可用时由本地兜底生效）
	 */
	@Scheduled(cron = "0 40 3 * * ?")
	public void cleanBySchedule() {
		jobFallback.run("onceJobClean", 600, this::doClean);
	}

	private void doClean() {
		Date before = retentionBefore();
		int total = 0;
		for (int i = 0; i < MAX_BATCH; i++) {
			List<Integer> ids = xxlJobInfoDao.findExpiredOnceJobIds(before, BATCH_SIZE);
			if (ids == null || ids.isEmpty()) {
				break;
			}
			for (Integer id : ids) {
				total += xxlJobInfoDao.deleteExpiredOnceJob(id);
			}
			if (ids.size() < BATCH_SIZE) {
				break;
			}
		}
		log.info("一次性任务记录清理完成（保留 {} 天，早于 {}），删除 {} 条", retentionDays, before, total);
	}

	private Date retentionBefore() {
		Calendar calendar = Calendar.getInstance();
		calendar.add(Calendar.DAY_OF_YEAR, -Math.max(1, retentionDays));
		return calendar.getTime();
	}

}
