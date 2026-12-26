package com.cloudwaer.workflow.serve.config;

import com.cloudwaer.job.api.dto.OnceJobDTO;
import com.cloudwaer.job.api.feign.JobInternalFeignClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * workflow 与调度中心的桥：把「待办超时」「流程到期下线」登记成一次性任务。
 *
 * <p>
 * 所有调用都吞异常只记日志 —— 调度中心不可用时不能让流程发布/审批主链路失败； 到点语义由 {@code WorkflowJobTasks} 的 handler
 * 执行，本地兜底扫描负责补漏。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkflowJobSupport {

	/** 本服务在调度中心登记的执行器名 */
	public static final String APPNAME = "cloudwaer-workflow-serve";

	/** 待办超时 handler */
	public static final String HANDLER_TASK_TIMEOUT = "workflowTaskTimeoutHandler";

	/** 流程到期下线 handler */
	public static final String HANDLER_DEF_EXPIRE = "workflowDefExpireHandler";

	public static final String BIZ_TASK_TIMEOUT_PREFIX = "wf-task-timeout-";

	public static final String BIZ_DEF_EXPIRE_PREFIX = "workflow-def-expire-";

	private final JobInternalFeignClient jobClient;

	/**
	 * 登记/更新待办的超时任务
	 */
	public void scheduleTaskTimeout(String taskId, LocalDateTime dueTime) {
		if (taskId == null || dueTime == null) {
			return;
		}
		if (!dueTime.isAfter(LocalDateTime.now())) {
			// 已经过期：交给本地兜底扫描立刻处理，不再登记
			log.debug("[workflow] 待办已过期，跳过登记: taskId={}", taskId);
			return;
		}
		OnceJobDTO dto = new OnceJobDTO();
		dto.setBizKey(BIZ_TASK_TIMEOUT_PREFIX + taskId);
		dto.setAppname(APPNAME);
		dto.setHandler(HANDLER_TASK_TIMEOUT);
		dto.setParam(taskId);
		dto.setTriggerTime(dueTime);
		invoke("登记待办超时任务", dto);
	}

	public void cancelTaskTimeout(String taskId) {
		if (taskId == null) {
			return;
		}
		try {
			jobClient.disable(BIZ_TASK_TIMEOUT_PREFIX + taskId);
		}
		catch (Exception e) {
			log.warn("[workflow] 停用待办超时任务失败: taskId={}, err={}", taskId, e.getMessage());
		}
	}

	/**
	 * 登记/更新流程到期下线任务
	 */
	public void scheduleDefExpire(Long defId, LocalDateTime endTime) {
		if (defId == null || endTime == null) {
			return;
		}
		if (!endTime.isAfter(LocalDateTime.now())) {
			log.debug("[workflow] 流程到期时间已过，跳过登记: defId={}", defId);
			return;
		}
		OnceJobDTO dto = new OnceJobDTO();
		dto.setBizKey(BIZ_DEF_EXPIRE_PREFIX + defId);
		dto.setAppname(APPNAME);
		dto.setHandler(HANDLER_DEF_EXPIRE);
		dto.setParam(String.valueOf(defId));
		dto.setTriggerTime(endTime);
		invoke("登记流程到期下线任务", dto);
	}

	public void cancelDefExpire(Long defId) {
		if (defId == null) {
			return;
		}
		try {
			jobClient.disable(BIZ_DEF_EXPIRE_PREFIX + defId);
		}
		catch (Exception e) {
			log.warn("[workflow] 停用流程到期任务失败: defId={}, err={}", defId, e.getMessage());
		}
	}

	private void invoke(String action, OnceJobDTO dto) {
		try {
			jobClient.upsert(dto);
			log.info("[workflow] {}: bizKey={}, triggerTime={}", action, dto.getBizKey(), dto.getTriggerTime());
		}
		catch (Exception e) {
			log.warn("[workflow] {}失败（不影响主链路，将由本地兜底扫描补漏）: bizKey={}, err={}", action, dto.getBizKey(), e.getMessage());
		}
	}

}
