package com.cloudwaer.workflow.serve.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cloudwaer.common.core.annotation.RequireLogin;
import com.cloudwaer.common.core.result.Result;
import com.cloudwaer.common.core.util.SecurityContextUtil;
import com.cloudwaer.workflow.api.enums.InstanceStatus;
import com.cloudwaer.workflow.api.enums.TaskStatus;
import com.cloudwaer.workflow.serve.entity.WfInstance;
import com.cloudwaer.workflow.serve.entity.WfTask;
import com.cloudwaer.workflow.serve.mapper.WfInstanceMapper;
import com.cloudwaer.workflow.serve.mapper.WfTaskMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 首页数据大屏·工作流统计（个人视角 + 运行中全局）。
 *
 * @author cloudwaer
 */
@Slf4j
@RestController
@RequestMapping("/workflow/dashboard")
@Tag(name = "工作流大屏统计", description = "待办/申请/发起/运行/今日完成/超时计数")
public class WorkflowDashboardController {

	@Autowired
	private WfTaskMapper taskMapper;

	@Autowired
	private WfInstanceMapper instanceMapper;

	@GetMapping("/summary")
	@RequireLogin
	@Operation(summary = "工作流统计", description = "待办、我的申请（我发起且运行中）、我发起的、运行中、今日完成、超时")
	public Result<WorkflowDashboardDTO> summary() {
		String username = SecurityContextUtil.getCurrentUsername();
		WorkflowDashboardDTO dto = new WorkflowDashboardDTO();
		if (username == null || username.isBlank()) {
			return Result.success(dto);
		}
		List<Long> roleIds = SecurityContextUtil.getCurrentRoleIds();
		LocalDateTime today = LocalDate.now().atStartOfDay();
		LocalDateTime now = LocalDateTime.now();

		dto.setTodoCount(taskMapper.selectCount(todoWrapper(username, roleIds)));
		dto.setTimeoutCount(taskMapper.selectCount(todoWrapper(username, roleIds).lt(WfTask::getDueTime, now)));
		dto.setTodayDoneCount(taskMapper.selectCount(new LambdaQueryWrapper<WfTask>().eq(WfTask::getAssignee, username)
			.eq(WfTask::getTaskStatus, TaskStatus.COMPLETED.getCode())
			.ge(WfTask::getCompleteTime, today)));

		dto.setInitiatedCount(instanceMapper
			.selectCount(new LambdaQueryWrapper<WfInstance>().eq(WfInstance::getStartUser, username)));
		dto.setMyApplyCount(
				instanceMapper.selectCount(new LambdaQueryWrapper<WfInstance>().eq(WfInstance::getStartUser, username)
					.eq(WfInstance::getInstStatus, InstanceStatus.RUNNING.getCode())));
		dto.setRunningCount(instanceMapper.selectCount(
				new LambdaQueryWrapper<WfInstance>().eq(WfInstance::getInstStatus, InstanceStatus.RUNNING.getCode())));
		return Result.success(dto);
	}

	/**
	 * 与待办列表同口径：PENDING/CLAIMED + 本人/候选人/角色候选组
	 */
	private LambdaQueryWrapper<WfTask> todoWrapper(String username, List<Long> roleIds) {
		LambdaQueryWrapper<WfTask> wrapper = new LambdaQueryWrapper<>();
		wrapper.in(WfTask::getTaskStatus, TaskStatus.PENDING.getCode(), TaskStatus.CLAIMED.getCode());
		wrapper.and(w -> {
			w.eq(WfTask::getAssignee, username).or().like(WfTask::getCandidateUsers, username);
			if (roleIds != null) {
				for (Long roleId : roleIds) {
					w.or().apply("FIND_IN_SET({0}, candidate_groups)", roleId);
				}
			}
		});
		return wrapper;
	}

	/**
	 * 大屏统计响应
	 */
	@Data
	public static class WorkflowDashboardDTO {

		/**
		 * 我的待办
		 */
		private long todoCount;

		/**
		 * 我的申请（我发起且仍在运行）
		 */
		private long myApplyCount;

		/**
		 * 我发起的（全部）
		 */
		private long initiatedCount;

		/**
		 * 运行中实例（全局）
		 */
		private long runningCount;

		/**
		 * 今日我完成的任务
		 */
		private long todayDoneCount;

		/**
		 * 我的超时待办
		 */
		private long timeoutCount;

	}

}
