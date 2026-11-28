package com.cloudwaer.search.api.dto;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;

/**
 * 业务模块 → 聚合器的检索结果。
 *
 * @author cloudwaer
 */
@Data
public class ModuleSearchResultDTO implements Serializable {

	private static final long serialVersionUID = 1L;

	private String module;

	private long tookMs;

	private List<SearchHitDTO> hits = new ArrayList<>();

}
