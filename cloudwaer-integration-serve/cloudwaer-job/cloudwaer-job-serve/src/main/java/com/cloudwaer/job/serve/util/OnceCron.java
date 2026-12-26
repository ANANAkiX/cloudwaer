package com.cloudwaer.job.serve.util;

import java.time.LocalDateTime;

/**
 * 把「某个时刻执行一次」翻译成 xxl-job 用的 Quartz cron（7 段，最后一段是年份）。
 *
 * <p>
 * 例：{@code 2026-12-31 22:48:07} → {@code 7 48 22 31 12 ? 2026}
 * </p>
 *
 * @author cloudwaer
 */
public final class OnceCron {

	private OnceCron() {
	}

	public static String of(LocalDateTime time) {
		return String.format("%d %d %d %d %d ? %d", time.getSecond(), time.getMinute(), time.getHour(),
				time.getDayOfMonth(), time.getMonthValue(), time.getYear());
	}

}
