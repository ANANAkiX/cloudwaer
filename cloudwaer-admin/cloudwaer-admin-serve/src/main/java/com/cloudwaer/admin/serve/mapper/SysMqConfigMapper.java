package com.cloudwaer.admin.serve.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudwaer.admin.serve.entity.SysMqConfig;
import org.apache.ibatis.annotations.Mapper;

/**
 * MQ 连接配置 Mapper
 *
 * @author cloudwaer
 */
@Mapper
public interface SysMqConfigMapper extends BaseMapper<SysMqConfig> {

}
