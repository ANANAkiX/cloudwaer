package com.cloudwaer.workflow.serve.service;

import com.cloudwaer.admin.api.dto.SendMessageDTO;
import com.cloudwaer.admin.api.feign.AdminFeignClient;
import com.cloudwaer.admin.api.dto.UserDTO;
import com.cloudwaer.common.core.result.Result;
import com.cloudwaer.workflow.api.enums.InstanceStatus;
import com.cloudwaer.workflow.api.enums.TaskStatus;
import com.cloudwaer.workflow.serve.config.WorkflowJobSupport;
import com.cloudwaer.workflow.serve.entity.WfDefinition;
import com.cloudwaer.workflow.serve.entity.WfHistory;
import com.cloudwaer.workflow.serve.entity.WfInstance;
import com.cloudwaer.workflow.serve.entity.WfTask;
import com.cloudwaer.workflow.serve.mapper.WfDefinitionMapper;
import com.cloudwaer.workflow.serve.mapper.WfHistoryMapper;
import com.cloudwaer.workflow.serve.mapper.WfInstanceMapper;
import com.cloudwaer.workflow.serve.mapper.WfTaskMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程超时/到期处理。
 *
 * <p>
 * 待办超时：把该待办置 {@code TIMEOUT}，同一实例其余未完成待办一并置超时，实例置 {@code TIMEOUT}
 * （非终态，发起人可重新发起），写时间线并通知发起人。 流程到期：只把定义置下线（{@code def_status=3}），不动已申请实例。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowTimeoutService {

	private final WfTaskMapper taskMapper;

	private final WfInstanceMapper instanceMapper;

	private final WfDefinitionMapper defMapper;

	private final WfHistoryMapper historyMapper;

	private final WorkflowJobSupport jobSupport;

	private final AdminFeignClient adminFeignClient;

	/**
	 * 把某个待办置为超时，并连带处理同实例的其它待办与实例状态
	 */
	@Transactional(rollbackFor = Exception.class)
	public boolean timeoutTask(String taskId) {
		WfTask task = taskMapper.selectOne(new LambdaQueryWrapper<WfTask>().eq(WfTask::getTaskId, taskId));
		if (task == null) {
			return false;
		}
		Integer status = task.getTaskStatus();
		if (status == null || (status != TaskStatus.PENDING.getCode() && status != TaskStatus.CLAIMED.getCode())) {
			// 已完成/已驳回/已被别的超时调用处理过
			jobSupport.cancelTaskTimeout(taskId);
			return false;
		}

		LocalDateTime now = LocalDateTime.now();
		List<WfTask> pendingTasks = taskMapper
			.selectList(new LambdaQueryWrapper<WfTask>().eq(WfTask::getInstanceId, task.getInstanceId())
				.in(WfTask::getTaskStatus, TaskStatus.PENDING.getCode(), TaskStatus.CLAIMED.getCode()));
		for (WfTask pending : pendingTasks) {
			pending.setTaskStatus(TaskStatus.TIMEOUT.getCode());
			pending.setUpdateTime(now);
			taskMapper.updateById(pending);
			jobSupport.cancelTaskTimeout(pending.getTaskId());
		}

		WfInstance instance = instanceMapper
			.selectOne(new LambdaQueryWrapper<WfInstance>().eq(WfInstance::getInstanceId, task.getInstanceId()));
		if (instance != null) {
			instance.setInstStatus(InstanceStatus.TIMEOUT.getCode());
			instance.setEndTime(now);
			instanceMapper.updateById(instance);
		}

		recordHistory(task, now);
		notifyStarter(instance, task);
		log.warn("[workflow] 待办超时: taskId={}, instanceId={}, 连带 {} 条待办", taskId, task.getInstanceId(),
				pendingTasks.size());
		return true;
	}

	/**
	 * 流程到期下线：只改定义状态，不动已申请实例
	 */
	@Transactional(rollbackFor = Exception.class)
	public boolean expireDefinition(Long defId) {
		WfDefinition def = defMapper.selectById(defId);
		if (def == null) {
			return false;
		}
		if (def.getEndTime() == null || def.getEndTime().isAfter(LocalDateTime.now())) {
			return false;
		}
		if (def.getDefStatus() == null || def.getDefStatus() != 1) {
			return false;
		}
		def.setDefStatus(3);
		def.setUpdateTime(LocalDateTime.now());
		defMapper.updateById(def);
		jobSupport.cancelDefExpire(defId);
		log.warn("[workflow] 流程到期自动下线: defId={}, defKey={}, endTime={}", defId, def.getDefKey(), def.getEndTime());
		return true;
	}

	private void recordHistory(WfTask task, LocalDateTime now) {
		try {
			WfHistory history = new WfHistory();
			history.setInstanceId(task.getInstanceId());
			history.setTaskId(task.getTaskId());
			history.setNodeId(task.getNodeId());
			history.setNodeName(task.getNodeName());
			history.setNodeType("user_task");
			history.setAction("timeout");
			history.setOperator("system");
			history.setDetail("节点超时，待办与实例已置为超时");
			history.setResult("timeout");
			history.setCreateTime(now);
			historyMapper.insert(history);
		}
		catch (Exception e) {
			log.warn("[workflow] 写超时历史失败: taskId={}, err={}", task.getTaskId(), e.getMessage());
		}
	}

	private void notifyStarter(WfInstance instance, WfTask task) {
		if (instance == null || instance.getStartUser() == null || instance.getStartUser().isBlank()) {
			return;
		}
		try {
			SendMessageDTO message = new SendMessageDTO();
			Result<UserDTO> userResult = adminFeignClient.getUserByUsername(instance.getStartUser());
			UserDTO user = userResult == null ? null : userResult.getData();
			if (user == null || user.getId() == null) {
				return;
			}
			message.setUserIds(List.of(user.getId()));
			message.setMsgType("SYSTEM");
			message.setTitle("流程已超时");
			message
				.setContent("您发起的流程「" + (instance.getTitle() == null ? instance.getInstanceId() : instance.getTitle())
						+ "」在节点「" + task.getNodeName() + "」超时，已置为超时，可重新发起。");
			message.setBizType("workflow_instance");
			message.setBizId(instance.getInstanceId());
			adminFeignClient.sendMessage(message);
		}
		catch (Exception e) {
			log.warn("[workflow] 超时通知发送失败: instanceId={}, err={}", instance.getInstanceId(), e.getMessage());
		}
	}

}
