package com.cloudwaer.common.job;

import com.xxl.job.core.executor.impl.XxlJobSpringExecutor;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;

/**
 * XXL-JOB 执行器生命周期：把执行器启动推迟到 {@link ApplicationReadyEvent}。
 *
 * <p>
 * 执行器内置 {@code SmartInitializingSingleton} 回调，会在容器刷新阶段（Web 服务器监听之前）启动 注册线程——第一次向调度中心上报必然
 * {@code Connection refused}（30 秒后重试自愈，但启动日志报错）。 这里手动持有执行器实例（不注册为容器
 * Bean，避免回调提前触发），就绪事件时再扫描 handler 并启动， 销毁时同步 stop。
 * </p>
 *
 * @author cloudwaer
 */
public class XxlJobExecutorLifecycle implements ApplicationListener<ApplicationReadyEvent>, DisposableBean {

	private final XxlJobSpringExecutor executor;

	private volatile boolean started;

	public XxlJobExecutorLifecycle(XxlJobSpringExecutor executor) {
		this.executor = executor;
	}

	@Override
	public void onApplicationEvent(ApplicationReadyEvent event) {
		if (started) {
			return;
		}
		started = true;
		// 等价于执行器的 SmartInitializingSingleton 回调：扫描 @XxlJob handler + 启动注册/回调线程
		executor.afterSingletonsInstantiated();
	}

	@Override
	public void destroy() {
		if (started) {
			executor.destroy();
		}
	}

}
