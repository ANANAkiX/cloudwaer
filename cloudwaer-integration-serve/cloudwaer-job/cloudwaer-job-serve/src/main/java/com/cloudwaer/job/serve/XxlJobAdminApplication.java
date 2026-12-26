package com.cloudwaer.job.serve;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;

/**
 * 调度中心启动类。
 *
 * <p>
 * scanBasePackages 扩到 com.cloudwaer 是为了加载平台公共组件（SecurityContextUtil / TokenService /
 * JwtConfig / 权限过滤器），从而复用 cloudwaer 的 RBAC 登录体系。
 * </p>
 *
 * <p>
 * 排除 {@code MybatisPlusConfig}：上游调度中心用原生 mybatis + XML mapper，本模块刻意不引入
 * mybatis-plus（会与上游的 Mapper 构建器冲突），该配置类在无 MP 依赖时无法加载。
 * </p>
 *
 * @author xuxueli 2018-10-28 00:38:13
 */
@SpringBootApplication
@ComponentScan(basePackages = "com.cloudwaer", excludeFilters = @ComponentScan.Filter(
		type = FilterType.REGEX, pattern = "com\\.cloudwaer\\.common\\.core\\.config\\.MybatisPlusConfig"))
public class XxlJobAdminApplication {

	public static void main(String[] args) {
		// 配置文件名独立为 job-admin（而非 application）：内嵌进 cloudwaer-boot 时，
		// 依赖 jar 里的 application.properties 会污染 boot 的端口/上下文路径，改名后用
		// spring.config.name 显式加载，两种部署方式互不影响。
		new SpringApplicationBuilder(XxlJobAdminApplication.class).properties("spring.config.name=job-admin")
			.run(args);
	}

}
