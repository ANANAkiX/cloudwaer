package com.cloudwaer.common.log.store.model;

import com.cloudwaer.common.log.model.LogRecord;
import lombok.Data;

import java.util.List;

/**
 * 请求日志搜索结果
 */
@Data
public class LogSearchResult {

	private List<LogRecord> records;

	private long total;

	public LogSearchResult() {
	}

	public LogSearchResult(List<LogRecord> records, long total) {
		this.records = records;
		this.total = total;
	}

}
