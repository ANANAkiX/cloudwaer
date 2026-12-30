package com.cloudwaer.common.mq.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * MQ 日志记录配置：独立 JDBC 数据源直写 cloudwaer_mq 库，与宿主主数据源无关。
 *
 * @author cloudwaer
 */
@Data
@ConfigurationProperties(prefix = "cloudwaer.mq.log")
public class MqLogProperties {

	/** 是否启用消息日志记录（false：记录器空转，默认） */
	private boolean enabled = false;

	/** 日志库 JDBC URL（如 jdbc:mysql://localhost:3306/cloudwaer_mq） */
	private String jdbcUrl;

	private String username = "root";

	private String password = "root";

	/** 日志专用连接池大小（记录量小，够用即可） */
	private int poolSize = 2;

}
