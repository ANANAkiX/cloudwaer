package com.cloudwaer.common.log.store.saver;

import com.cloudwaer.common.log.model.LogRecord;
import com.cloudwaer.common.log.service.LogSaver;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Date;

/**
 * 请求日志落 MySQL（sys_request_log 表，平台库）
 */
@RequiredArgsConstructor
public class DatabaseLogSaver implements LogSaver {

	private static final String INSERT_SQL = "INSERT INTO sys_request_log "
			+ "(service, ip, http_method, uri, class_name, method_name, success, level, error, create_time) "
			+ "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

	private final JdbcTemplate jdbcTemplate;

	@Override
	public void save(LogRecord r) {
		jdbcTemplate.update(INSERT_SQL, empty(r.getService()), empty(r.getIp()), empty(r.getHttpMethod()),
				empty(r.getUri()), empty(r.getClassName()), empty(r.getMethodName()), r.isSuccess() ? 1 : 0,
				empty(r.getLevel()), empty(r.getError()), new Date(r.getTimestamp()));
	}

	private static String empty(String s) {
		return s == null ? "" : s;
	}

}
