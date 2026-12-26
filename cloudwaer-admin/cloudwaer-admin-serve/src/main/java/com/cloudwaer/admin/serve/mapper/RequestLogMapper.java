package com.cloudwaer.admin.serve.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudwaer.admin.serve.entity.RequestLog;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Date;

@Mapper
public interface RequestLogMapper extends BaseMapper<RequestLog> {

	/**
	 * 分批删除早于指定时间的请求日志（避免一次大事务）
	 */
	@Delete("DELETE FROM sys_request_log WHERE create_time < #{before} LIMIT #{limit}")
	int deleteBefore(@Param("before") Date before, @Param("limit") int limit);

}
