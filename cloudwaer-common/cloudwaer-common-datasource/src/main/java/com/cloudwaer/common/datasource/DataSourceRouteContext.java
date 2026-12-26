package com.cloudwaer.common.datasource;

import com.baomidou.dynamic.datasource.toolkit.DynamicDataSourceContextHolder;

import java.util.function.Supplier;

/**
 * 手动数据源路由上下文。
 *
 * <p>
 * 包路径切面只覆盖「方法调用线程」；xxl-job 调度线程、触发池等<b>自建线程</b>不继承 ThreadLocal， 会回落 primary（单体 boot 里是
 * admin），必须用本工具显式绑定路由键（如嵌入式调度中心的 "job"）。
 * </p>
 *
 * @author cloudwaer
 */
public final class DataSourceRouteContext {

	private DataSourceRouteContext() {
	}

	/**
	 * 把 Runnable 包装为「固定路由键执行」的 Runnable，用于 new Thread / ThreadFactory 场景。
	 */
	public static Runnable wrap(String routeKey, Runnable action) {
		return () -> runAs(routeKey, action);
	}

	public static void push(String routeKey) {
		DynamicDataSourceContextHolder.push(routeKey);
	}

	public static void pop() {
		DynamicDataSourceContextHolder.poll();
	}

	public static void runAs(String routeKey, Runnable action) {
		DynamicDataSourceContextHolder.push(routeKey);
		try {
			action.run();
		}
		finally {
			DynamicDataSourceContextHolder.poll();
		}
	}

	public static <T> T callAs(String routeKey, Supplier<T> supplier) {
		DynamicDataSourceContextHolder.push(routeKey);
		try {
			return supplier.get();
		}
		finally {
			DynamicDataSourceContextHolder.poll();
		}
	}

}
