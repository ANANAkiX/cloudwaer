package com.cloudwaer.workflow.serve.service;

import com.cloudwaer.common.core.dto.PageDTO;
import com.cloudwaer.common.core.dto.PageResult;
import com.cloudwaer.workflow.api.dto.WorkflowDefDTO;
import com.cloudwaer.workflow.api.dto.WorkflowNodeDTO;
import com.cloudwaer.workflow.api.dto.WorkflowEdgeDTO;

import java.util.List;

/**
 * 流程定义服务
 */
public interface WorkflowDefService {

	Long saveDef(WorkflowDefDTO dto);

	WorkflowDefDTO getDetail(Long id);

	PageResult<WorkflowDefDTO> list(PageDTO pageDTO, String category, String keyword);

	/** 可申请流程（仅已发布，每个 defKey 一行，不含 DSL） */
	PageResult<WorkflowDefDTO> listStartable(PageDTO pageDTO, String category, String keyword);

	/** 该流程的全部草稿（未发布），按更新时间倒序 */
	List<WorkflowDefDTO> listDrafts(String defKey);

	/** 历史版本：已发布后下架的（已归档 / 已下线），不含当前已发布与未发布草稿 */
	List<WorkflowDefDTO> listHistory(String defKey);

	boolean publish(Long id);

	boolean offline(Long id);

	boolean deleteDef(Long id);

	/** 恢复历史版本：以该版本内容生成新的草稿版本（历史不变） */
	Long rollback(Long id);

	WorkflowDefDTO getByKeyAndVersion(String defKey, Integer version);

}
