package com.cloudwaer.workflow.serve.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudwaer.common.core.dto.PageDTO;
import com.cloudwaer.common.core.dto.PageResult;
import com.cloudwaer.common.core.exception.BusinessException;
import com.cloudwaer.common.core.util.SecurityContextUtil;
import com.cloudwaer.workflow.api.dto.ProcessStartDTO;
import com.cloudwaer.workflow.api.dto.WorkflowHistoryDTO;
import com.cloudwaer.workflow.api.dto.WorkflowInstanceDTO;
import com.cloudwaer.workflow.api.enums.InstanceStatus;
import com.cloudwaer.workflow.api.enums.TaskStatus;
import com.cloudwaer.workflow.serve.config.WorkflowJobSupport;
import com.cloudwaer.workflow.serve.engine.*;
import com.cloudwaer.workflow.serve.entity.WfDefinition;
import com.cloudwaer.workflow.serve.entity.WfHistory;
import com.cloudwaer.workflow.serve.entity.WfInstance;
import com.cloudwaer.workflow.serve.entity.WfTask;
import com.cloudwaer.workflow.serve.mapper.WfDefinitionMapper;
import com.cloudwaer.workflow.serve.mapper.WfHistoryMapper;
import com.cloudwaer.workflow.serve.mapper.WfInstanceMapper;
import com.cloudwaer.workflow.serve.mapper.WfTaskMapper;
import com.cloudwaer.workflow.serve.service.InstanceNodeFormService;
import com.cloudwaer.workflow.serve.service.WorkflowInstanceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class WorkflowInstanceServiceImpl implements WorkflowInstanceService {

	@Autowired
	private WfInstanceMapper instanceMapper;

	@Autowired
	private WfTaskMapper taskMapper;

	@Autowired
	private WfDefinitionMapper defMapper;

	@Autowired
	private ProcessEngine processEngine;

	@Autowired
	private DslParser dslParser;

	@Autowired
	private WfHistoryMapper historyMapper;

	@Autowired
	private InstanceNodeFormService instanceNodeFormService;

	@Autowired
	private WorkflowJobSupport jobSupport;

	@Override
	@Transactional(rollbackFor = Exception.class)
	public String startProcess(ProcessStartDTO dto) {
		String username = SecurityContextUtil.getCurrentUsername();
		if (username == null || username.isBlank()) {
			throw new BusinessException("用户未登录");
		}

		// 查找最新已发布版本
		WfDefinition def = defMapper
			.selectOne(new LambdaQueryWrapper<WfDefinition>().eq(WfDefinition::getDefKey, dto.getDefKey())
				.eq(WfDefinition::getDefStatus, 1)
				.orderByDesc(WfDefinition::getVersion)
				.last("LIMIT 1"));
		if (def == null) {
			throw new BusinessException("流程定义不存在或未发布: " + dto.getDefKey());
		}

		// 校验 endTime
		if (def.getEndTime() != null && def.getEndTime().isBefore(LocalDateTime.now())) {
			throw new BusinessException("流程已过期");
		}

		Map<String, Object> variables = dto.getVariables() != null ? new HashMap<>(dto.getVariables())
				: new HashMap<>();
		variables.put("startUser", username);
		variables.put("defKey", dto.getDefKey());

		// 通过引擎启动
		String instanceId = processEngine.startProcess(dto.getDefKey(), def.getDslJson(), dto.getBusinessKey(),
				dto.getTitle(), dto.getFormJson(), username, dto.getPriority(), variables, def.getId());

		// 初始化节点表单记录
		instanceNodeFormService.initNodeForms(instanceId, dto.getDefKey(), def.getVersion(), def.getDslJson());

		// 更新实例的 defId/defVersion
		WfInstance instance = instanceMapper
			.selectOne(new LambdaQueryWrapper<WfInstance>().eq(WfInstance::getInstanceId, instanceId));
		if (instance != null) {
			instance.setDefId(def.getId());
			instance.setDefVersion(def.getVersion());
			instance.setDueTime(def.getEndTime());
			instanceMapper.updateById(instance);
		}

		return instanceId;
	}

	@Override
	public PageResult<WorkflowInstanceDTO> listStarted(PageDTO pageDTO) {
		String username = SecurityContextUtil.getCurrentUsername();
		Page<WfInstance> page = new Page<>(pageDTO.getCurrent(), pageDTO.getSize());
		LambdaQueryWrapper<WfInstance> wrapper = new LambdaQueryWrapper<>();
		wrapper.eq(WfInstance::getStartUser, username);
		wrapper.orderByDesc(WfInstance::getCreateTime);
		IPage<WfInstance> result = instanceMapper.selectPage(page, wrapper);
		return toPageResult(result);
	}

	@Override
	public PageResult<WorkflowInstanceDTO> listAll(PageDTO pageDTO, String status, String keyword) {
		Page<WfInstance> page = new Page<>(pageDTO.getCurrent(), pageDTO.getSize());
		LambdaQueryWrapper<WfInstance> wrapper = new LambdaQueryWrapper<>();
		if (status != null && !status.isBlank() && !"all".equals(status)) {
			wrapper.eq(WfInstance::getInstStatus, Integer.parseInt(status));
		}
		if (keyword != null && !keyword.isBlank()) {
			wrapper.and(w -> w.like(WfInstance::getTitle, keyword).or().like(WfInstance::getDefName, keyword));
		}
		wrapper.orderByDesc(WfInstance::getCreateTime);
		IPage<WfInstance> result = instanceMapper.selectPage(page, wrapper);
		PageResult<WorkflowInstanceDTO> pageResult = toPageResult(result);
		fillCategory(pageResult.getRecords());
		return pageResult;
	}

	/**
	 * 按 defKey 补齐流程分类：优先取当前已发布定义，其次任意版本（定义已删时留空）
	 */
	private void fillCategory(List<WorkflowInstanceDTO> records) {
		if (records == null || records.isEmpty()) {
			return;
		}
		List<String> defKeys = records.stream()
			.map(WorkflowInstanceDTO::getDefKey)
			.filter(k -> k != null && !k.isBlank())
			.distinct()
			.toList();
		if (defKeys.isEmpty()) {
			return;
		}
		Map<String, String> categoryByKey = new HashMap<>();
		defMapper
			.selectList(new LambdaQueryWrapper<WfDefinition>().in(WfDefinition::getDefKey, defKeys)
				.eq(WfDefinition::getDefStatus, 1))
			.forEach(d -> categoryByKey.putIfAbsent(d.getDefKey(), d.getCategory()));
		List<String> missing = defKeys.stream().filter(k -> !categoryByKey.containsKey(k)).toList();
		if (!missing.isEmpty()) {
			defMapper
				.selectList(new LambdaQueryWrapper<WfDefinition>().in(WfDefinition::getDefKey, missing)
					.orderByDesc(WfDefinition::getVersion))
				.forEach(d -> categoryByKey.putIfAbsent(d.getDefKey(), d.getCategory()));
		}
		records.forEach(r -> r.setCategory(categoryByKey.get(r.getDefKey())));
	}

	@Override
	public WorkflowInstanceDTO getDetail(String instanceId) {
		WfInstance instance = instanceMapper
			.selectOne(new LambdaQueryWrapper<WfInstance>().eq(WfInstance::getInstanceId, instanceId));
		if (instance == null) {
			throw new BusinessException("流程实例不存在");
		}
		WorkflowInstanceDTO dto = new WorkflowInstanceDTO();
		BeanUtils.copyProperties(instance, dto);
		InstanceStatus s = InstanceStatus.getByCode(instance.getInstStatus());
		dto.setStatusDesc(s != null ? s.getDesc() : "未知");
		return dto;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public boolean suspend(String instanceId) {
		WfInstance instance = getRunning(instanceId);
		instance.setInstStatus(InstanceStatus.SUSPENDED.getCode());
		instanceMapper.updateById(instance);
		return true;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public boolean activate(String instanceId) {
		WfInstance instance = instanceMapper
			.selectOne(new LambdaQueryWrapper<WfInstance>().eq(WfInstance::getInstanceId, instanceId));
		if (instance == null) {
			throw new BusinessException("流程实例不存在");
		}
		if (instance.getInstStatus() == null || instance.getInstStatus() != InstanceStatus.SUSPENDED.getCode()) {
			throw new BusinessException("仅挂起状态可激活");
		}
		instance.setInstStatus(InstanceStatus.RUNNING.getCode());
		instanceMapper.updateById(instance);
		return true;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public boolean terminate(String instanceId) {
		WfInstance instance = getRunning(instanceId);
		instance.setInstStatus(InstanceStatus.TERMINATED.getCode());
		instance.setEndTime(LocalDateTime.now());
		instanceMapper.updateById(instance);

		// 同步取消所有待处理/已认领任务
		List<WfTask> pendingTasks = listOpenTasks(instanceId);
		taskMapper.update(null, new LambdaUpdateWrapper<WfTask>().set(WfTask::getTaskStatus, 5) // canceled
			.eq(WfTask::getInstanceId, instanceId)
			.in(WfTask::getTaskStatus, 0, 1)); // pending/claimed
		// 任务已取消，其一次性超时任务同步停用
		cancelTaskTimeouts(pendingTasks);
		return true;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public boolean restart(String instanceId) {
		String username = SecurityContextUtil.getCurrentUsername();
		WfInstance instance = instanceMapper
			.selectOne(new LambdaQueryWrapper<WfInstance>().eq(WfInstance::getInstanceId, instanceId));
		if (instance == null) {
			throw new BusinessException("流程实例不存在");
		}
		Integer instStatus = instance.getInstStatus();
		boolean restartable = instStatus != null
				&& (instStatus == InstanceStatus.REJECTED.getCode() || instStatus == InstanceStatus.TIMEOUT.getCode());
		if (!restartable) {
			throw new BusinessException("仅被驳回或已超时的流程可重新发起");
		}
		// 重新发起同样要求流程仍处于发布态且未过期
		WfDefinition restartDef = defMapper.selectById(instance.getDefId());
		if (restartDef == null || restartDef.getDefStatus() == null || restartDef.getDefStatus() != 1) {
			throw new BusinessException("流程已下线，无法重新发起");
		}
		if (restartDef.getEndTime() != null && restartDef.getEndTime().isBefore(LocalDateTime.now())) {
			throw new BusinessException("流程已过期，无法重新发起");
		}
		instance.setInstStatus(InstanceStatus.RUNNING.getCode());
		instance.setEndTime(null);
		instanceMapper.updateById(instance);

		// 从开始节点重新驱动
		try {
			WfDefinition def = defMapper.selectById(instance.getDefId());
			if (def != null && def.getDslJson() != null) {
				DslDefinition dsl = dslParser.parse(def.getDslJson());
				DslNode startNode = dsl.findStartNode();
				if (startNode != null) {
					ExecutionContext ctx = new ExecutionContext();
					ctx.setInstanceId(instanceId);
					ctx.setDefKey(instance.getDefKey());
					ctx.setDefVersion(instance.getDefVersion());
					ctx.setOperator(username);
					// 加载变量
					if (instance.getVarsJson() != null) {
						try {
							var varsMap = new com.fasterxml.jackson.databind.ObjectMapper()
								.readValue(instance.getVarsJson(), java.util.Map.class);
							ctx.getVariables().putAll(varsMap);
						}
						catch (Exception ignored) {
						}
					}
					processEngine.advance(dsl, ctx, startNode);
					log.info("流程已重启: instanceId={}", instanceId);
				}
			}
		}
		catch (Exception e) {
			log.error("重启流程异常: instanceId={}, err={}", instanceId, e.getMessage(), e);
		}
		return true;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public boolean deleteInstance(String instanceId) {
		// 实例删除后其待办不再推进，先停用对应的一次性超时任务
		cancelTaskTimeouts(listOpenTasks(instanceId));
		instanceMapper.delete(new LambdaQueryWrapper<WfInstance>().eq(WfInstance::getInstanceId, instanceId));
		return true;
	}

	private List<WfTask> listOpenTasks(String instanceId) {
		return taskMapper.selectList(new LambdaQueryWrapper<WfTask>().eq(WfTask::getInstanceId, instanceId)
			.in(WfTask::getTaskStatus, TaskStatus.PENDING.getCode(), TaskStatus.CLAIMED.getCode()));
	}

	private void cancelTaskTimeouts(List<WfTask> tasks) {
		for (WfTask task : tasks) {
			jobSupport.cancelTaskTimeout(task.getTaskId());
		}
	}

	private WfInstance getRunning(String instanceId) {
		WfInstance instance = instanceMapper
			.selectOne(new LambdaQueryWrapper<WfInstance>().eq(WfInstance::getInstanceId, instanceId));
		if (instance == null) {
			throw new BusinessException("流程实例不存在");
		}
		if (instance.getInstStatus() == null || instance.getInstStatus() != InstanceStatus.RUNNING.getCode()) {
			throw new BusinessException("流程不在运行中");
		}
		return instance;
	}

	private PageResult<WorkflowInstanceDTO> toPageResult(IPage<WfInstance> result) {
		List<WorkflowInstanceDTO> records = result.getRecords().stream().map(inst -> {
			WorkflowInstanceDTO dto = new WorkflowInstanceDTO();
			BeanUtils.copyProperties(inst, dto);
			InstanceStatus s = InstanceStatus.getByCode(inst.getInstStatus());
			dto.setStatusDesc(s != null ? s.getDesc() : "未知");
			return dto;
		}).toList();
		return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
	}

	@Override
	public java.util.List<WorkflowHistoryDTO> getHistory(String instanceId) {
		// 1) 真实历史：时间升序，同秒按 id 兜底
		java.util.List<WfHistory> records = historyMapper
			.selectList(new LambdaQueryWrapper<WfHistory>().eq(WfHistory::getInstanceId, instanceId)
				.orderByAsc(WfHistory::getCreateTime)
				.orderByAsc(WfHistory::getId));
		// toList() 不可变，需 ArrayList 才能末尾 append 等待记录
		java.util.List<WorkflowHistoryDTO> list = new java.util.ArrayList<>(records.stream().map(h -> {
			WorkflowHistoryDTO dto = new WorkflowHistoryDTO();
			dto.setId(h.getId());
			dto.setInstanceId(h.getInstanceId());
			dto.setTaskId(h.getTaskId());
			dto.setNodeId(h.getNodeId());
			dto.setNodeName(h.getNodeName());
			dto.setNodeType(h.getNodeType());
			dto.setAction(h.getAction());
			dto.setOperator(h.getOperator());
			dto.setDetail(h.getDetail());
			dto.setResult(h.getResult());
			dto.setDurationMs(h.getDurationMs());
			dto.setCreateTime(h.getCreateTime());
			return dto;
		}).toList());

		// 2) 末尾追加唯一一条「等待xxx处理」：仅流程未结束时追加
		// 结束 = 已完成(1) / 被驳回(3) / 已终止(4) / 已取消(5)；运行中(0)、挂起(2) 均等待
		WfInstance inst = instanceMapper
			.selectOne(new LambdaQueryWrapper<WfInstance>().eq(WfInstance::getInstanceId, instanceId));
		if (inst == null || inst.getInstStatus() == null) {
			return list;
		}
		int st = inst.getInstStatus();
		boolean finished = st == 1 || st == 3 || st == 4 || st == 5;
		if (finished) {
			return list;
		}

		// 当前待办任务 → 等待处理人/候选人
		java.util.List<WfTask> activeTasks = taskMapper
			.selectList(new LambdaQueryWrapper<WfTask>().eq(WfTask::getInstanceId, instanceId)
				.in(WfTask::getTaskStatus, 0, 1)
				.orderByAsc(WfTask::getCreateTime));

		WorkflowHistoryDTO wait = new WorkflowHistoryDTO();
		wait.setInstanceId(instanceId);
		// id 置为 null，前端按时间排序展示；不落库
		wait.setId(null);
		wait.setAction("wait");
		if (!activeTasks.isEmpty()) {
			WfTask t = activeTasks.get(0);
			wait.setTaskId(t.getTaskId());
			wait.setNodeId(t.getNodeId());
			wait.setNodeName(t.getNodeName());
			wait.setNodeType("user_task");
			String who = t.getAssignee();
			if (who == null || who.isBlank()) {
				who = t.getCandidateUsers();
			}
			if (who == null || who.isBlank()) {
				who = "相关处理人";
			}
			// 多人候选取第一个展示名
			if (who.contains(",")) {
				who = who.split(",")[0].trim();
			}
			wait.setOperator(null);
			wait.setDetail("等待 " + who + " 处理");
		}
		else {
			// 无任务但仍在运行：定时器/触发器/条件等待
			String nodeId = inst.getCurrentNodes();
			wait.setNodeId(nodeId);
			wait.setNodeName(nodeId);
			wait.setDetail("等待节点处理");
		}
		// 时间戳放在最后一条历史之后（同秒也可，前端会按 id/时间排到末尾）
		wait.setCreateTime(records.isEmpty() ? LocalDateTime.now() : records.get(records.size() - 1).getCreateTime());
		list.add(wait);
		return list;
	}

}
