package com.cloudwaer.workflow.serve.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cloudwaer.common.job.JobFallback;
import com.cloudwaer.workflow.api.enums.TaskStatus;
import com.cloudwaer.workflow.serve.entity.WfDefinition;
import com.cloudwaer.workflow.serve.entity.WfTask;
import com.cloudwaer.workflow.serve.mapper.WfDefinitionMapper;
import com.cloudwaer.workflow.serve.mapper.WfTaskMapper;
import com.cloudwaer.workflow.serve.service.WorkflowTimeoutService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程相关的定时任务：待办超时、流程到期下线，以及调度中心不可用时的本地兜底扫描。
 *
 * <p>
 * 主链路是「每个待办/每个流程到期时间点各登记一个一次性任务」，这里只负责执行； {@code scanFallback} 受 {@link JobFallback}
 * 保护：调度中心可用时让位，不可用时每分钟扫一次补漏。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
@Component
@EnableScheduling
@RequiredArgsConstructor
public class WorkflowJobTasks {

	private final WorkflowTimeoutService timeoutService;

	private final WfTaskMapper taskMapper;

	private final WfDefinitionMapper defMapper;

	private final JobFallback jobFallback;

	/**
	 * 待办超时（参数：taskId）
	 */
	@XxlJob("workflowTaskTimeoutHandler")
	public void taskTimeout() {
		String taskId = XxlJobHelper.getJobParam();
		if (taskId == null || taskId.isBlank()) {
			log.warn("[workflow] 待办超时任务缺少 taskId 参数");
			return;
		}
		timeoutService.timeoutTask(taskId.trim());
	}

	/**
	 * 流程到期下线（参数：defId）
	 */
	@XxlJob("workflowDefExpireHandler")
	public void defExpire() {
		String defId = XxlJobHelper.getJobParam();
		if (defId == null || defId.isBlank()) {
			log.warn("[workflow] 流程到期任务缺少 defId 参数");
			return;
		}
		timeoutService.expireDefinition(Long.valueOf(defId.trim()));
	}

	/**
	 * 调度中心不可用时的本地兜底：每分钟补扫一次到期数据
	 */
	@Scheduled(cron = "0 * * * * ?")
	public void scanFallback() {
		jobFallback.run("wfTimeoutScan", 55, this::scan);
	}

	private void scan() {
		LocalDateTime now = LocalDateTime.now();
		List<WfTask> dueTasks = taskMapper.selectList(new LambdaQueryWrapper<WfTask>()
			.in(WfTask::getTaskStatus, TaskStatus.PENDING.getCode(), TaskStatus.CLAIMED.getCode())
			.isNotNull(WfTask::getDueTime)
			.le(WfTask::getDueTime, now));
		for (WfTask task : dueTasks) {
			timeoutService.timeoutTask(task.getTaskId());
		}
		List<WfDefinition> expiredDefs = defMapper
			.selectList(new LambdaQueryWrapper<WfDefinition>().eq(WfDefinition::getDefStatus, 1)
				.isNotNull(WfDefinition::getEndTime)
				.le(WfDefinition::getEndTime, now));
		for (WfDefinition def : expiredDefs) {
			timeoutService.expireDefinition(def.getId());
		}
		if (!dueTasks.isEmpty() || !expiredDefs.isEmpty()) {
			log.warn("[workflow] 本地兜底扫描：超时待办 {} 条，到期流程 {} 个", dueTasks.size(), expiredDefs.size());
		}
	}

}
