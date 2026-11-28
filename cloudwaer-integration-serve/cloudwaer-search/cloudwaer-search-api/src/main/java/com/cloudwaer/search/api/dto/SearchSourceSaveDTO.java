package com.cloudwaer.search.api.dto;

import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 保存检索源 + 字段开关。
 *
 * @author cloudwaer
 */
@Data
public class SearchSourceSaveDTO implements Serializable {

	private static final long serialVersionUID = 1L;

	private SearchSourceDTO source;

	private List<SearchFieldDTO> fields;

}
