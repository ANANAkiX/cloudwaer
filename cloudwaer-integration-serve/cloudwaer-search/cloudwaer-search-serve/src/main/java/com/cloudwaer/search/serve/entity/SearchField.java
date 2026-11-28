package com.cloudwaer.search.serve.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.cloudwaer.common.core.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 可检索字段配置实体。
 *
 * @author cloudwaer
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("search_field")
public class SearchField extends BaseEntity {

	private String sourceKey;

	private String fieldKey;

	private String columnName;

	private String label;

	/** exact|prefix|contains */
	private String matchMode;

	private Integer boost;

	private Integer enabled;

	private Integer sort;

}
