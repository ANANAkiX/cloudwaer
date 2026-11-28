package com.cloudwaer.search.api.dto;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;

/**
 * 全局检索聚合结果。
 *
 * @author cloudwaer
 */
@Data
public class GlobalSearchResultDTO implements Serializable {

	private static final long serialVersionUID = 1L;

	private String keyword;

	/** 各组截断前命中总数 */
	private int total;

	private long costMs;

	private List<SearchHitDTO> actions = new ArrayList<>();

	private List<SearchHitDTO> lists = new ArrayList<>();

	private List<SearchHitDTO> details = new ArrayList<>();

}
