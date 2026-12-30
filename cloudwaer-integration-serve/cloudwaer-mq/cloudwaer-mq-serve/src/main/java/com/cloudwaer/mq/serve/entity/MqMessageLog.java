package com.cloudwaer.mq.serve.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * MQ 消息日志（发送/消费/执行），表 cloudwaer_mq.mq_message_log
 *
 * @author cloudwaer
 */
@Data
@TableName("mq_message_log")
public class MqMessageLog {

	@TableId(type = IdType.AUTO)
	private Long id;

	/** send-发送，consume-消费，exec-执行 */
	private String logType;

	private String topic;

	private String tag;

	private String payload;

	/** success / failed */
	private String result;

	private String errorMsg;

	/** 来源应用名 */
	private String source;

	private String consumer;

	/** 执行上下文 JSON */
	private String detail;

	private Integer costMs;

	private LocalDateTime createTime;

}
