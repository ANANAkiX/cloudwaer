package com.cloudwaer.search.api.dto;

import java.io.Serializable;
import lombok.Data;

/**
 * 检索源全量导出请求（ES 同步用）。
 *
 * @author cloudwaer
 */
@Data
public class ExportRequestDTO implements Serializable {

	private static final long serialVersionUID = 1L;

	/** 检索源 key */
	private String sourceKey;

	/** 起始位置 */
	private int offset;

	/** 条数上限 */
	private int limit = 500;

}
