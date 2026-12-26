package com.cloudwaer.boot;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 单体 jar 启动短参数：把 {@code -n/-y 特性名} 翻译成标准 Spring 配置覆盖。
 *
 * <p>
 * 打包始终包含全部依赖（ES/MQ/JOB/Sentinel 等都在 jar 内），运行时用启动参数决定哪些外部依赖参与：
 * </p>
 *
 * <pre>
 * java -jar cloudwaer-boot.jar                    # 默认：es/mq 关、job/sentinel 开
 * java -jar cloudwaer-boot.jar -n job,sentinel    # 纯本地：关闭调度执行器与 Sentinel
 * java -jar cloudwaer-boot.jar -y es              # 启用 ES（请求日志双写 MySQL+ES），需先启动 Elasticsearch
 * java -jar cloudwaer-boot.jar -y mq              # 启用 RabbitMQ（先 net start RabbitMQ）
 * java -jar cloudwaer-boot.jar -y es -n redis-cache
 * java -jar cloudwaer-boot.jar --enable=es --disable=mq
 * </pre>
 *
 * <p>
 * {@code -n} 与 {@code -y} 同名特性时按出现顺序后者生效；未知特性名会打印合法清单后忽略，不影响其余启动参数。
 * </p>
 *
 * @author cloudwaer
 */
public final class BootFeatureFlags {

	private static final String DISABLE_SHORT = "-n";

	private static final String ENABLE_SHORT = "-y";

	private static final String DISABLE_LONG = "--disable";

	private static final String ENABLE_LONG = "--enable";

	/**
	 * 特性名 → 启用时的配置覆盖 / 关闭时的配置覆盖（key=value 形式，追加为 --key=value）
	 */
	private static final Map<String, Feature> FEATURES = new LinkedHashMap<>();

	static {
		FEATURES.put("es",
				new Feature(List.of("cloudwaer.log-store.store=both"), List.of("cloudwaer.log-store.store=mysql")));
		FEATURES.put("mq", new Feature(List.of("cloudwaer.mq.enabled=true", "management.health.rabbit.enabled=true"),
				List.of("cloudwaer.mq.enabled=false", "management.health.rabbit.enabled=false")));
		FEATURES.put("job", new Feature(List.of("cloudwaer.job.enabled=true"), List.of("cloudwaer.job.enabled=false")));
		FEATURES.put("sentinel", new Feature(List.of("spring.cloud.sentinel.enabled=true"),
				List.of("spring.cloud.sentinel.enabled=false")));
		FEATURES.put("captcha",
				new Feature(List.of("cloudwaer.captcha.enabled=true"), List.of("cloudwaer.captcha.enabled=false")));
		FEATURES.put("redis-cache", new Feature(List.of("cloudwaer.redis.cache.enabled=true"),
				List.of("cloudwaer.redis.cache.enabled=false")));
		FEATURES.put("idempotence", new Feature(List.of("cloudwaer.idempotence.enabled=true"),
				List.of("cloudwaer.idempotence.enabled=false")));
	}

	private BootFeatureFlags() {
	}

	/**
	 * 重写启动参数：去掉 {@code -n/-y/--disable/--enable}，追加对应的 {@code --key=value}。
	 */
	public static String[] rewriteArgs(String[] args) {
		if (args == null || args.length == 0) {
			return args;
		}
		List<String> passthrough = new ArrayList<>(args.length + 8);
		Map<String, Boolean> decisions = new LinkedHashMap<>();
		for (int i = 0; i < args.length; i++) {
			String arg = args[i];
			if (arg == null) {
				continue;
			}
			Boolean enable = null;
			String payload = null;
			if (arg.equals(DISABLE_SHORT) || arg.equals(DISABLE_LONG)) {
				enable = Boolean.FALSE;
				if (i + 1 < args.length) {
					payload = args[++i];
				}
			}
			else if (arg.equals(ENABLE_SHORT) || arg.equals(ENABLE_LONG)) {
				enable = Boolean.TRUE;
				if (i + 1 < args.length) {
					payload = args[++i];
				}
			}
			else if (arg.startsWith(DISABLE_SHORT + "=")) {
				enable = Boolean.FALSE;
				payload = arg.substring(DISABLE_SHORT.length() + 1);
			}
			else if (arg.startsWith(ENABLE_SHORT + "=")) {
				enable = Boolean.TRUE;
				payload = arg.substring(ENABLE_SHORT.length() + 1);
			}
			else if (arg.startsWith(DISABLE_LONG + "=")) {
				enable = Boolean.FALSE;
				payload = arg.substring(DISABLE_LONG.length() + 1);
			}
			else if (arg.startsWith(ENABLE_LONG + "=")) {
				enable = Boolean.TRUE;
				payload = arg.substring(ENABLE_LONG.length() + 1);
			}
			if (enable == null) {
				passthrough.add(arg);
				continue;
			}
			if (payload == null || payload.isBlank()) {
				warn("参数 " + arg + " 缺少特性名，已忽略");
				continue;
			}
			collect(payload, enable, decisions);
		}
		for (Map.Entry<String, Boolean> entry : decisions.entrySet()) {
			Feature feature = FEATURES.get(entry.getKey());
			List<String> overrides = entry.getValue() ? feature.enabledOverrides() : feature.disabledOverrides();
			for (String override : overrides) {
				passthrough.add("--" + override);
			}
			System.out.println("[boot] 特性 " + entry.getKey() + "=" + (entry.getValue() ? "启用" : "关闭") + " ("
					+ String.join(", ", overrides) + ")");
		}
		return passthrough.toArray(new String[0]);
	}

	private static void collect(String raw, boolean enable, Map<String, Boolean> decisions) {
		for (String part : raw.split(",")) {
			String feature = part.trim().toLowerCase(Locale.ROOT);
			if (feature.isEmpty()) {
				continue;
			}
			if (FEATURES.containsKey(feature)) {
				decisions.put(feature, enable);
			}
			else {
				warn("未知特性 '" + feature + "'，可选值: " + String.join(", ", FEATURES.keySet()));
			}
		}
	}

	private static void warn(String message) {
		System.err.println("[boot] " + message);
	}

	/**
	 * 支持的短名（用于帮助/自检）。
	 */
	public static Set<String> supportedFeatures() {
		return Set.copyOf(FEATURES.keySet());
	}

	/**
	 * 特性名 → 启用/关闭时的配置覆盖项（用于文档与自检）。
	 */
	public static Map<String, Feature> featureFlags() {
		return Map.copyOf(FEATURES);
	}

	/**
	 * 单个特性的开关映射。
	 *
	 * @param enabledOverrides 启用时追加的 {@code key=value}
	 * @param disabledOverrides 关闭时追加的 {@code key=value}
	 */
	public record Feature(List<String> enabledOverrides, List<String> disabledOverrides) {
	}

}
