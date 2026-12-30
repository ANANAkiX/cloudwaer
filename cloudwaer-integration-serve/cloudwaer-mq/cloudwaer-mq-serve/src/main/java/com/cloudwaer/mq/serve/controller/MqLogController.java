package com.cloudwaer.mq.serve.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cloudwaer.common.core.annotation.PermissionCode;
import com.cloudwaer.common.core.result.Result;
import com.cloudwaer.mq.serve.entity.MqMessageLog;
import com.cloudwaer.mq.serve.service.MqMessageLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * MQ 消息日志控制器（发送/消费/执行记录查询）
 *
 * @author cloudwaer
 */
@RestController
@RequestMapping("/mq/log")
@Tag(name = "MQ 消息日志", description = "消息发送/消费/执行日志分页查询")
public class MqLogController {

	@Autowired
	private MqMessageLogService messageLogService;

	/**
	 * 日志分页（菜单码 mq:log:view 兼作查询权限）
	 */
	@GetMapping("/list")
	@PermissionCode("mq:log:view")
	@Operation(summary = "消息日志分页", description = "按类型/主题/结果筛选的分页查询")
	public Result<IPage<MqMessageLog>> list(@RequestParam(defaultValue = "1") long pageNum,
			@RequestParam(defaultValue = "20") long pageSize, @RequestParam(required = false) String logType,
			@RequestParam(required = false) String topic, @RequestParam(required = false) String result) {
		return Result.success(messageLogService.page(pageNum, pageSize, logType, topic, result));
	}

}
