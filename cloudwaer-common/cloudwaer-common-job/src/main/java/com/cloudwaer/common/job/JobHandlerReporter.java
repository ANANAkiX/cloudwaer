package com.cloudwaer.common.job;

import com.cloudwaer.common.job.config.JobExecutorProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/**
 * 把本服务的 JobHandler 名单上报给调度中心。
 *
 * <p>
 * 上报时机：应用就绪时一次；失败则每 60 秒重试，直到成功为止；收到「调度中心上线」事件时立即重报 （复用 Redis Stream
 * 的那条广播，无需新增轮询）。调度中心据此提供「JobHandler 下拉选择」。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
public class JobHandlerReporter {

	private static final Duration TIMEOUT = Duration.ofSeconds(3);

	private final JobExecutorProperties properties;

	private final Environment environment;

	private final ApplicationContext applicationContext;

	private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

	private final AtomicBoolean reporting = new AtomicBoolean(false);

	public JobHandlerReporter(JobExecutorProperties properties, Environment environment,
			ApplicationContext applicationContext) {
		this.properties = properties;
		this.environment = environment;
		this.applicationContext = applicationContext;
	}

	@EventListener(ApplicationReadyEvent.class)
	public void onReady() {
		reportAsync();
	}

	/**
	 * 立即上报（收到调度中心上线事件时调用）
	 */
	public void reportNow() {
		reportAsync();
	}

	private void reportAsync() {
		if (!properties.isEnabled() || !StringUtils.hasText(properties.getAdminAddresses())
				|| !reporting.compareAndSet(false, true)) {
			return;
		}
		Thread thread = new Thread(this::loop, "job-handler-reporter");
		thread.setDaemon(true);
		thread.start();
	}

	private void loop() {
		try {
			while (true) {
				if (tryReport()) {
					return;
				}
				Thread.sleep(60_000L);
			}
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		finally {
			reporting.set(false);
		}
	}

	private boolean tryReport() {
		List<String> handlers = JobHandlerScanner.scan(applicationContext);
		if (handlers.isEmpty()) {
			log.debug("[job] 本服务没有 @XxlJob 方法，跳过 handler 上报");
			return true;
		}
		String appname = environment.getProperty("spring.application.name", "cloudwaer-executor");
		String url = trimSlash(properties.getAdminAddresses()) + "/api/handlers/report";
		String body = "{\"appname\":\"" + appname + "\",\"handlers\":["
				+ handlers.stream().map(h -> "\"" + h + "\"").collect(Collectors.joining(",")) + "]}";
		try {
			HttpRequest.Builder builder = HttpRequest.newBuilder()
				.uri(URI.create(url))
				.timeout(TIMEOUT)
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(body));
			if (StringUtils.hasText(properties.getAccessToken())) {
				builder.header("XXL-JOB-ACCESS-TOKEN", properties.getAccessToken());
			}
			HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
			if (response.statusCode() / 100 != 2 || !response.body().contains("\"code\":200")) {
				log.warn("[job] JobHandler 上报未成功（60s 后重试）: status={}, body={}", response.statusCode(), response.body());
				return false;
			}
			log.info("[job] 已上报 {} 个 JobHandler 到调度中心: {}", handlers.size(), handlers);
			return true;
		}
		catch (Exception e) {
			log.warn("[job] JobHandler 上报失败（60s 后重试）: {}", e.getMessage());
			return false;
		}
	}

	private String trimSlash(String url) {
		return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
	}

}
