package com.cloudwaer.common.log.store.saver;

import com.cloudwaer.common.log.model.LogRecord;
import com.cloudwaer.common.log.service.LogSaver;
import com.cloudwaer.common.log.store.config.LogStoreProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * 组合落地：按 store 配置分发到 MySQL / ES，任一失败不影响主请求与其他通道。 同时保留原 Slf4jLogSaver 的 REQ_LOG
 * 行输出（文件日志采集兼容）。
 */
@Slf4j
@RequiredArgsConstructor
public class CompositeLogSaver implements LogSaver {

	private final List<LogSaver> delegates;

	private final LogStoreProperties properties;

	@Override
	public void save(LogRecord r) {
		// 采集范围开关：error 模式只保留 error / exception
		if ("error".equalsIgnoreCase(properties.getLevel()) && !isErrorLevel(r.getLevel())) {
			return;
		}
		log.info(
				"REQ_LOG | time={} | service={} | ip={} | method={} | uri={} | class={} | func={} | level={} | success={} | err={}",
				r.getTimestamp(), r.getService(), r.getIp(), r.getHttpMethod(), r.getUri(), r.getClassName(),
				r.getMethodName(), r.getLevel(), r.isSuccess(), safe(r.getError()));
		for (LogSaver saver : delegates) {
			try {
				saver.save(r);
			}
			catch (Exception e) {
				log.warn("LogSaver {} failed: {}", saver.getClass().getSimpleName(), e.getMessage());
			}
		}
	}

	private static boolean isErrorLevel(String level) {
		return "error".equalsIgnoreCase(level) || "exception".equalsIgnoreCase(level);
	}

	private static String safe(String s) {
		return s == null ? "" : s.replaceAll("\r|\n", " ");
	}

}
