package com.cloudwaer.common.log.store.saver;

import com.cloudwaer.common.log.model.LogRecord;
import com.cloudwaer.common.log.service.LogSaver;
import com.cloudwaer.common.log.store.es.EsLogClient;
import lombok.RequiredArgsConstructor;

/**
 * 请求日志写 ES
 */
@RequiredArgsConstructor
public class EsLogSaver implements LogSaver {

	private final EsLogClient esLogClient;

	@Override
	public void save(LogRecord r) {
		try {
			esLogClient.index(r);
		}
		catch (Exception e) {
			throw new IllegalStateException("ES index failed: " + e.getMessage(), e);
		}
	}

}
