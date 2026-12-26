package com.cloudwaer.common.job;

import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.ApplicationContext;
import org.springframework.util.StringUtils;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 扫描本进程内的 {@code @XxlJob} 方法名。
 *
 * <p>
 * 上游 core 只提供按名字取 handler（{@code XxlJobExecutor.loadJobHandler(name)}），没有列举接口， 这里自己扫一遍
 * Spring 容器——与 core 注册 handler 的依据完全一致（都是 {@code @XxlJob} 注解）， 用于把本服务的 handler
 * 名单上报给调度中心，供前端「JobHandler」下拉选择。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
public final class JobHandlerScanner {

	private JobHandlerScanner() {
	}

	public static List<String> scan(ApplicationContext context) {
		Set<String> names = new LinkedHashSet<>();
		for (String beanName : context.getBeanDefinitionNames()) {
			Class<?> type;
			try {
				type = AopUtils.getTargetClass(context.getBean(beanName));
			}
			catch (Exception e) {
				// 部分 bean 懒加载失败不影响整体扫描
				continue;
			}
			collect(type, names);
		}
		return new ArrayList<>(names);
	}

	private static void collect(Class<?> type, Set<String> names) {
		for (Method method : type.getDeclaredMethods()) {
			XxlJob annotation = method.getAnnotation(XxlJob.class);
			if (annotation != null && StringUtils.hasText(annotation.value())) {
				names.add(annotation.value());
			}
		}
	}

}
