package com.cloudwaer.search.api.dto;

import java.io.Serializable;
import lombok.Data;

/**
 * 可检索字段开关。
 *
 * @author cloudwaer
 */
@Data
public class SearchFieldDTO implements Serializable {

	private static final long serialVersionUID = 1L;

	private String id;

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
