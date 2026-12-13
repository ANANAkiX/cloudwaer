package com.cloudwaer.workflow.serve.engine.listener;

import com.cloudwaer.workflow.serve.engine.action.NotifyActionExecutor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * 站内信通知监听器：任务创建时给处理人/候选人发通知（不是给操作者）
 */
@Slf4j
@Component
public class NotifyTaskListener implements NodeScopedListener {

	@Autowired
	private ApplicationEventPublisher eventPublisher;

	@Override
	public String getEventType() {
		return "task:create";
	}

	@Override
	public void onEvent(WorkflowEvent event) {
		log.info("[NOTIFY] 任务创建通知: instance={}, task={}, node={}", event.getInstanceId(), event.getTaskId(),
				event.getNodeName());
		// payload 由 UserTaskNodeExecutor 传入：处理人或候选用户
		Object payload = event.getPayload();
		String target = payload != null ? String.valueOf(payload) : null;
		if (target == null || target.isBlank()) {
			log.info("[NOTIFY] 无处理人/候选人，跳过通知: task={}", event.getTaskId());
			return;
		}
		if (target.contains(",")) {
			target = target.split(",")[0].trim();
		}
		eventPublisher.publishEvent(new NotifyActionExecutor.NotifyEvent(this, "inner", target, "新任务提醒",
				"您有新的待办任务: " + event.getNodeName(), event.getInstanceId()));
	}

}
