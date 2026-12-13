package com.cloudwaer.search.serve.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudwaer.search.serve.entity.SearchField;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 检索字段 Mapper。
 *
 * @author cloudwaer
 */
@Mapper
public interface SearchFieldMapper extends BaseMapper<SearchField> {

	/**
	 * 物理删除该检索源下全部字段。唯一键 uk_source_field 不含软删标记， 逻辑删后再插会 DuplicateKey，全量替换前必须物理清掉。
	 */
	@Delete("DELETE FROM search_field WHERE source_key = #{sourceKey}")
	int physicalDeleteBySourceKey(@Param("sourceKey") String sourceKey);

}
