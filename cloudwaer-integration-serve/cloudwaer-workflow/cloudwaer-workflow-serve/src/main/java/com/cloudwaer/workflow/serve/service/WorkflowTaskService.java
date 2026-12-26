package com.cloudwaer.workflow.serve.service;

import com.cloudwaer.common.core.dto.PageDTO;
import com.cloudwaer.common.core.dto.PageResult;
import com.cloudwaer.workflow.api.dto.TaskCompleteDTO;
import com.cloudwaer.workflow.api.dto.WorkflowTaskDTO;

/**
 * 用户任务服务
 */
public interface WorkflowTaskService {

	PageResult<WorkflowTaskDTO> listTodo(PageDTO pageDTO);

	PageResult<WorkflowTaskDTO> listDone(PageDTO pageDTO);

	/**
	 * 已超时的待办（与「待办/已办」并列的独立视图）
	 */
	PageResult<WorkflowTaskDTO> listTimeout(PageDTO pageDTO);

	PageResult<WorkflowTaskDTO> listByInstance(String instanceId);

	boolean claim(String taskId);

	boolean complete(TaskCompleteDTO dto);

	WorkflowTaskDTO getDetail(String taskId);

	boolean deleteTask(String taskId);

}
