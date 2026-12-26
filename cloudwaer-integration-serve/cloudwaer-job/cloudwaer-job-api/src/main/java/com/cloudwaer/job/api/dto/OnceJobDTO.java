package com.cloudwaer.job.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 一次性定时任务（业务侧按时间点排一次执行）。
 *
 * <p>
 * 由业务服务（如 workflow）通过内部接口提交：按 {@code bizKey} 幂等， 同一 bizKey 重复提交会更新触发时间与参数，不会重复建任务。
 * </p>
 *
 * @author cloudwaer
 */
@Data
public class OnceJobDTO implements Serializable {

	private static final long serialVersionUID = 1L;

	/** 业务唯一键，如 wf-task-timeout-{taskId}、workflow-def-expire-{defId} */
	private String bizKey;

	/** 执行器 AppName，需与调度中心登记的执行器一致 */
	private String appname;

	/** JobHandler 名称（执行器内 @XxlJob 的值） */
	private String handler;

	/** 任务参数 */
	private String param;

	/** 触发时刻（本地时间） */
	private LocalDateTime triggerTime;

}
