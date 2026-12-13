package com.cloudwaer.workflow.serve.engine.node;

import com.cloudwaer.workflow.serve.engine.*;
import com.cloudwaer.workflow.serve.engine.action.NotifyActionExecutor;
import com.cloudwaer.workflow.serve.entity.WfCcRecord;
import com.cloudwaer.workflow.serve.mapper.WfCcRecordMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 抄送节点执行器：发送抄送通知，不阻断流程
 */
@Slf4j
@Component
public class CcNodeExecutor implements NodeExecutor {

	@Autowired
	private WfCcRecordMapper ccRecordMapper;

	@Autowired(required = false)
	private ApplicationEventPublisher appEventPublisher;

	@Override
	public String getNodeType() {
		return "cc";
	}

	@Override
	public NodeResult execute(DslNode node, ExecutionContext context) {
		// 抄送失败不阻断主流程
		try {
			WfCcRecord record = new WfCcRecord();
			record.setInstanceId(context.getInstanceId());
			record.setDefKey(context.getDefKey());
			record.setNodeId(node.getNodeId());
			record.setCcType(node.getAssigneeType() != null ? node.getAssigneeType() : "user");
			record.setCcTarget(node.getAssigneeVal());
			record.setCcBy(context.getOperator());
			record.setReadStatus(0);
			ccRecordMapper.insert(record);
			log.info("抄送已创建: instanceId={}, target={}", context.getInstanceId(), node.getAssigneeVal());
		}
		catch (Exception e) {
			log.error("抄送记录写入失败，不阻断流程: instanceId={}, err={}", context.getInstanceId(), e.getMessage(), e);
		}

		try {
			if (appEventPublisher != null && node.getAssigneeVal() != null && !node.getAssigneeVal().isBlank()) {
				appEventPublisher
					.publishEvent(new NotifyActionExecutor.NotifyEvent(this, "inner", node.getAssigneeVal(), "有人抄送给您",
							context.getOperator() + " 在流程中抄送给您，请查阅。", context.getInstanceId()));
			}
		}
		catch (Exception e) {
			log.error("抄送通知失败，不阻断流程: instanceId={}, err={}", context.getInstanceId(), e.getMessage(), e);
		}

		return NodeResult.auto(null);
	}

}
