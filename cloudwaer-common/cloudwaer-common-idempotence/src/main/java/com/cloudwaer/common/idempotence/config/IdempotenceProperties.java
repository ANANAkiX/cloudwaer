package com.cloudwaer.common.idempotence.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 幂等模块配置。
 *
 * @author cloudwaer
 */
@Data
@ConfigurationProperties(prefix = "cloudwaer.idempotence")
public class IdempotenceProperties {

	/**
	 * 是否启用 @Idempotent 切面
	 */
	private boolean enabled = true;

}
