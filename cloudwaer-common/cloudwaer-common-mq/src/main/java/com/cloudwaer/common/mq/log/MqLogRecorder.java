package com.cloudwaer.common.mq.log;

import com.cloudwaer.common.mq.config.MqLogProperties;
import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.slf4j.Slf4j;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Timestamp;

/**
 * MQ 消息日志记录器：独立 JDBC 数据源直写 mq_message_log（cloudwaer_mq 库）。
 *
 * <p>
 * 设计要点：与宿主主数据源完全解耦（宿主无需多数据源/ MapperScan）；连接懒建立； 任何记录失败只打 warn，绝不影响发送/消费主链路；enabled=false
 * 时整体空转。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
public class MqLogRecorder implements AutoCloseable {

	private static final String INSERT = """
			INSERT INTO mq_message_log
			  (log_type, topic, tag, payload, result, error_msg, source, consumer, detail, cost_ms, create_time)
			VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
			""";

	private final HikariDataSource dataSource;

	private final String source;

	public MqLogRecorder(MqLogProperties props, String source) {
		this.source = source == null || source.isBlank() ? "unknown" : source;
		if (props.isEnabled() && props.getJdbcUrl() != null && !props.getJdbcUrl().isBlank()) {
			HikariDataSource ds = new HikariDataSource();
			ds.setJdbcUrl(props.getJdbcUrl());
			ds.setUsername(props.getUsername());
			ds.setPassword(props.getPassword());
			ds.setMaximumPoolSize(props.getPoolSize());
			ds.setMinimumIdle(0);
			ds.setConnectionTimeout(5000);
			ds.setPoolName("mq-log");
			this.dataSource = ds;
		}
		else {
			this.dataSource = null;
		}
	}

	public boolean isEnabled() {
		return dataSource != null;
	}

	/** 通用记录入口（截断超长字段；失败仅告警） */
	public void record(String logType, String topic, String tag, String payload, String result, String errorMsg,
			String consumer, String detail, Integer costMs) {
		if (dataSource == null) {
			return;
		}
		try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(INSERT)) {
			ps.setString(1, logType);
			ps.setString(2, truncate(topic, 255));
			ps.setString(3, truncate(tag, 100));
			ps.setString(4, truncate(payload, 2000));
			ps.setString(5, result);
			ps.setString(6, truncate(errorMsg, 500));
			ps.setString(7, source);
			ps.setString(8, truncate(consumer, 100));
			ps.setString(9, truncate(detail, 1000));
			if (costMs == null) {
				ps.setNull(10, java.sql.Types.INTEGER);
			}
			else {
				ps.setInt(10, costMs);
			}
			ps.setTimestamp(11, new Timestamp(System.currentTimeMillis()));
			ps.executeUpdate();
		}
		catch (Exception e) {
			log.warn("[MqLog] 日志记录失败(不影响主链路): type={}, topic={}, err={}", logType, topic, e.getMessage());
		}
	}

	/** 发送记录 */
	public void recordSend(String topic, String tag, String payload, boolean success, String error, Integer costMs) {
		record("send", topic, tag, payload, success ? "success" : "failed", error, null, null, costMs);
	}

	/** 消费记录 */
	public void recordConsume(String topic, String payload, boolean success, String error, String consumer,
			Integer costMs) {
		record("consume", topic, null, payload, success ? "success" : "failed", error, consumer, null, costMs);
	}

	/** 执行记录（业务动作层，detail 为上下文 JSON） */
	public void recordExec(String topic, String payload, boolean success, String error, String detail, Integer costMs) {
		record("exec", topic, null, payload, success ? "success" : "failed", error, null, detail, costMs);
	}

	private static String truncate(String s, int max) {
		if (s == null) {
			return null;
		}
		return s.length() <= max ? s : s.substring(0, max);
	}

	@Override
	public void close() {
		if (dataSource != null) {
			dataSource.close();
		}
	}

}
