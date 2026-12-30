package com.cloudwaer.mq.serve.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudwaer.mq.serve.entity.MqMessageLog;
import com.cloudwaer.mq.serve.mapper.MqMessageLogMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * MQ 消息日志查询服务
 *
 * @author cloudwaer
 */
@Service
public class MqMessageLogService {

	@Autowired
	private MqMessageLogMapper messageLogMapper;

	/**
	 * 分页查询消息日志
	 * @param pageNum 页码（从 1 起）
	 * @param pageSize 每页条数
	 * @param logType 日志类型（send/consume/exec，可空=全部）
	 * @param topic 主题模糊匹配（可空）
	 * @param result 结果（success/failed，可空）
	 */
	public IPage<MqMessageLog> page(long pageNum, long pageSize, String logType, String topic, String result) {
		LambdaQueryWrapper<MqMessageLog> wrapper = new LambdaQueryWrapper<>();
		wrapper.eq(StringUtils.hasText(logType), MqMessageLog::getLogType, logType)
			.eq(StringUtils.hasText(result), MqMessageLog::getResult, result)
			.like(StringUtils.hasText(topic), MqMessageLog::getTopic, topic)
			.orderByDesc(MqMessageLog::getCreateTime);
		return messageLogMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
	}

}
