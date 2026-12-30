package com.cloudwaer.mq.serve.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudwaer.mq.serve.entity.MqMessageLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * MQ 消息日志 Mapper
 *
 * @author cloudwaer
 */
@Mapper
public interface MqMessageLogMapper extends BaseMapper<MqMessageLog> {

}
