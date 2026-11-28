package com.cloudwaer.search.serve.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudwaer.search.serve.entity.SearchSource;
import org.apache.ibatis.annotations.Mapper;

/**
 * 检索源 Mapper。
 *
 * @author cloudwaer
 */
@Mapper
public interface SearchSourceMapper extends BaseMapper<SearchSource> {

}
