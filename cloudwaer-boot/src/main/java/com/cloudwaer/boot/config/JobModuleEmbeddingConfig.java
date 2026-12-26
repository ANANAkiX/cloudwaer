package com.cloudwaer.boot.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 内嵌调度中心的路径适配。
 *
 * <p>
 * 调度中心控制器（com.cloudwaer.job.serve.controller）在独立部署时依赖 servlet context-path=/job； 内嵌进 boot
 * 后没有独立上下文路径，用统一前缀补上，保证前端 `/job/jobinfo/**`、执行器回调 `/job/api/**` 等路径与独立部署完全一致。
 * </p>
 *
 * @author cloudwaer
 */
@Configuration(proxyBeanMethods = false)
public class JobModuleEmbeddingConfig implements WebMvcConfigurer {

	@Override
	public void configurePathMatch(PathMatchConfigurer configurer) {
		configurer.addPathPrefix("/job", HandlerTypePredicate.forBasePackage("com.cloudwaer.job.serve.controller"));
	}

}
