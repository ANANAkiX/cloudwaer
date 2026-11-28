package com.cloudwaer.search.serve.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudwaer.search.serve.entity.SearchField;
import org.apache.ibatis.annotations.Mapper;

/**
 * 检索字段 Mapper。
 *
 * @author cloudwaer
 */
@Mapper
public interface SearchFieldMapper extends BaseMapper<SearchField> {

}
