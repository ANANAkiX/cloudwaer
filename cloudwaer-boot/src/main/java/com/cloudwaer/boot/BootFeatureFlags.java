package com.cloudwaer.boot;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 单体 jar 启动短参数：把 {@code -n mq,sentinel} 翻译成标准 Spring 配置覆盖。
 *
 * <p>
 * 用法（等价于直接传 {@code --cloudwaer.mq.enabled=false}）：
 * </p>
 *
 * <pre>
 * java -jar cloudwaer-boot.jar -n mq,sentinel
 * java -jar cloudwaer-boot.jar --disable=mq,captcha
 * java -jar cloudwaer-boot.jar -n mq -n sentinel
 * </pre>
 *
 * <p>
 * 未知特性名会打印合法清单后忽略，不影响其余启动参数。
 * </p>
 *
 * @author cloudwaer
 */
public final class BootFeatureFlags {

	private static final String FLAG_SHORT = "-n";

	private static final String FLAG_LONG = "--disable";

	private static final Map<String, String> FEATURE_PROPERTIES = new LinkedHashMap<>();

	static {
		FEATURE_PROPERTIES.put("mq", "cloudwaer.mq.enabled=false");
		FEATURE_PROPERTIES.put("sentinel", "spring.cloud.sentinel.enabled=false");
		FEATURE_PROPERTIES.put("captcha", "cloudwaer.captcha.enabled=false");
		FEATURE_PROPERTIES.put("redis-cache", "cloudwaer.redis.cache.enabled=false");
		FEATURE_PROPERTIES.put("idempotence", "cloudwaer.idempotence.enabled=false");
	}

	private BootFeatureFlags() {
	}

	/**
	 * 重写启动参数：去掉 {@code -n/--disable}，追加对应的 {@code --key=value}。
	 */
	public static String[] rewriteArgs(String[] args) {
		if (args == null || args.length == 0) {
			return args;
		}
		List<String> passthrough = new ArrayList<>(args.length + 4);
		Set<String> disabled = new LinkedHashSet<>();
		for (int i = 0; i < args.length; i++) {
			String arg = args[i];
			if (arg == null) {
				continue;
			}
			if (FLAG_SHORT.equals(arg) || FLAG_LONG.equals(arg)) {
				if (i + 1 >= args.length) {
					warn("参数 " + arg + " 缺少特性名，已忽略");
					continue;
				}
				collectDisabled(args[++i], disabled);
				continue;
			}
			if (arg.startsWith(FLAG_SHORT + "=")) {
				collectDisabled(arg.substring(FLAG_SHORT.length() + 1), disabled);
				continue;
			}
			if (arg.startsWith(FLAG_LONG + "=")) {
				collectDisabled(arg.substring(FLAG_LONG.length() + 1), disabled);
				continue;
			}
			passthrough.add(arg);
		}
		for (String feature : disabled) {
			String override = FEATURE_PROPERTIES.get(feature);
			if (override != null) {
				passthrough.add("--" + override);
			}
		}
		if (!disabled.isEmpty()) {
			System.out.println("[boot] 已按 -n 屏蔽特性: " + String.join(",", disabled));
		}
		return passthrough.toArray(new String[0]);
	}

	private static void collectDisabled(String raw, Set<String> disabled) {
		if (raw == null || raw.isBlank()) {
			warn("参数 -n 的特性名为空，已忽略");
			return;
		}
		for (String part : raw.split(",")) {
			String feature = part.trim().toLowerCase(Locale.ROOT);
			if (feature.isEmpty()) {
				continue;
			}
			if (FEATURE_PROPERTIES.containsKey(feature)) {
				disabled.add(feature);
			}
			else {
				warn("未知特性 '" + feature + "'，可选值: " + String.join(", ", FEATURE_PROPERTIES.keySet()));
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
		return Set.copyOf(FEATURE_PROPERTIES.keySet());
	}

	/**
	 * 特性名 → 配置覆盖项。
	 */
	public static Map<String, String> featureProperties() {
		return Map.copyOf(FEATURE_PROPERTIES);
	}

}
