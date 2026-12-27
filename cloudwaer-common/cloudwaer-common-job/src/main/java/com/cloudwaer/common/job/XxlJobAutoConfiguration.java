package com.cloudwaer.common.job;

import com.cloudwaer.common.job.config.JobExecutorProperties;
import com.cloudwaer.common.job.event.JobEventPublisher;
import com.cloudwaer.common.job.event.MqJobEventPublisher;
import com.cloudwaer.common.core.util.RedisUtil;
import com.cloudwaer.common.mq.publisher.MessagePublisher;
import com.cloudwaer.common.mq.stream.RedisStreamSubscriber;
import com.xxl.job.core.executor.impl.XxlJobSpringExecutor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationContext;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

/**
 * XXL-JOB 执行器自动配置。
 *
 * <p>
 * 接入方式：引依赖 + 配置 {@code cloudwaer.job.admin-addresses} 即注册执行器；appname 默认取
 * {@code spring.application.name}，各 serve 无需单独声明。单体 cloudwaer-boot 不配该地址，
 * 因此不注册执行器，继续走 @Scheduled。
 * </p>
 *
 * <p>
 * 降级：{@link JobExecutorHealth} 探测调度中心可达性（低频兜底 + 失败快速重探）， {@link JobScheduleGate} 据此决定本地
 * {@code @Scheduled} 是否让位，{@link JobFallback} 统一收口兜底执行； 若 classpath 上有 common-mq，则注册失败事件走
 * MQ（RabbitMQ → Redis Stream → 日志 自动降级）， 并订阅「调度中心上线」事件让健康缓存立即失效。
 * </p>
 *
 * @author cloudwaer
 */
@AutoConfiguration
// 事件通道依赖 common-mq 的 bean（MessagePublisher / RedisStreamSubscriber），必须排在它之后求值
@AutoConfigureAfter(name = "com.cloudwaer.common.mq.MqAutoConfiguration")
@ConditionalOnClass(XxlJobSpringExecutor.class)
@EnableConfigurationProperties(JobExecutorProperties.class)
public class XxlJobAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean
	public JobExecutorHealth jobExecutorHealth(JobExecutorProperties properties,
			ObjectProvider<JobEventPublisher> eventPublisherProvider) {
		JobExecutorHealth health = new JobExecutorHealth(properties);
		JobEventPublisher publisher = eventPublisherProvider.getIfAvailable();
		if (publisher != null) {
			health.setEventPublisher(publisher);
		}
		return health;
	}

	@Bean
	@ConditionalOnMissingBean
	public JobScheduleGate jobScheduleGate(JobExecutorProperties properties, JobExecutorHealth health) {
		return new JobScheduleGate(properties, health);
	}

	@Bean
	@ConditionalOnMissingBean
	public JobFallback jobFallback(JobScheduleGate gate, ObjectProvider<RedisUtil> redisUtilProvider) {
		return new JobFallback(gate, redisUtilProvider);
	}

	@Bean
	@ConditionalOnMissingBean
	public JobHandlerReporter jobHandlerReporter(JobExecutorProperties properties, Environment environment,
			org.springframework.context.ApplicationContext applicationContext) {
		return new JobHandlerReporter(properties, environment, applicationContext);
	}

	@Bean
	@ConditionalOnMissingBean
	@ConditionalOnExpression("'${cloudwaer.job.enabled:true}' == 'true'"
			+ " and T(org.springframework.util.StringUtils).hasText('${cloudwaer.job.admin-addresses:}')")
	public XxlJobExecutorLifecycle xxlJobExecutorLifecycle(JobExecutorProperties properties, Environment environment,
			ApplicationContext applicationContext) {
		XxlJobSpringExecutor executor = new XxlJobSpringExecutor();
		executor.setAdminAddresses(properties.getAdminAddresses());
		executor.setAppname(resolveAppname(properties, environment));
		executor.setAddress(properties.getAddress());
		executor.setIp(properties.getIp());
		executor.setPort(properties.getPort());
		executor.setAccessToken(properties.getAccessToken());
		executor.setLogPath(properties.getLogPath());
		executor.setLogRetentionDays(properties.getLogRetentionDays());
		// 执行器不是容器 Bean，ApplicationContext 由这里手动注入（handler 扫描需要）
		executor.setApplicationContext(applicationContext);
		// 启动推迟到 ApplicationReadyEvent（Tomcat 已监听），避免注册线程首次上报 Connection refused
		return new XxlJobExecutorLifecycle(executor);
	}

	private String resolveAppname(JobExecutorProperties properties, Environment environment) {
		if (StringUtils.hasText(properties.getAppname())) {
			return properties.getAppname();
		}
		return environment.getProperty("spring.application.name", "cloudwaer-executor");
	}

	/**
	 * 事件传输：classpath 上有 common-mq 时接入 MessagePublisher（含故障转移），否则空实现
	 */
	@Configuration(proxyBeanMethods = false)
	@ConditionalOnClass(MessagePublisher.class)
	static class JobEventPublisherConfiguration {

		@Bean
		@ConditionalOnMissingBean
		@ConditionalOnBean(MessagePublisher.class)
		public JobEventPublisher jobEventPublisher(MessagePublisher messagePublisher) {
			return new MqJobEventPublisher(messagePublisher);
		}

		@Bean
		@ConditionalOnMissingBean
		public JobEventPublisher noopJobEventPublisher() {
			return JobEventPublisher.NOOP;
		}

	}

	/**
	 * 订阅「调度中心上线」事件：classpath 上有 common-mq 的 Redis Stream 能力时生效
	 */
	@Configuration(proxyBeanMethods = false)
	@ConditionalOnClass(RedisStreamSubscriber.class)
	static class JobAdminOnlineSubscriberConfiguration {

		@Bean
		@ConditionalOnMissingBean
		public JobAdminOnlineSubscriber jobAdminOnlineSubscriber(
				ObjectProvider<RedisStreamSubscriber> subscriberProvider, JobExecutorHealth health,
				Environment environment, ObjectProvider<JobHandlerReporter> reporterProvider,
				JobExecutorProperties properties) {
			return new JobAdminOnlineSubscriber(subscriberProvider, health, environment, reporterProvider, properties);
		}

	}

}
