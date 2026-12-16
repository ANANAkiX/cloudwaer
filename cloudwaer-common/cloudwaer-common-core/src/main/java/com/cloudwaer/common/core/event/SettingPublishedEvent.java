package com.cloudwaer.common.core.event;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 设置发布完成事件（JVM 内 Spring 事件）。
 *
 * <p>
 * {@link com.cloudwaer.common.core.service.GlobalSettingService#publish} 完成快照写入与 Redis
 * pub/sub 广播后发出；common-mq 桥接为 MQ fanout 广播，跨实例触发快照刷新 （common-core 不反向依赖
 * common-mq，避免循环依赖）。
 * </p>
 *
 * @author cloudwaer
 */
@Getter
@RequiredArgsConstructor
public class SettingPublishedEvent {

	/**
	 * 本次发布时间戳（与 Redis 广播消息体一致）
	 */
	private final String publishTime;

}
