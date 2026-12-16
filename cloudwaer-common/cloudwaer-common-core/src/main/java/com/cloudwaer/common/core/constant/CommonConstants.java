package com.cloudwaer.common.core.constant;

/**
 * 公共常量类
 *
 * @author cloudwaer
 */
public class CommonConstants {

	/**
	 * 状态：删除
	 */
	public static final Integer STATUS_DELETE = 0;

	/**
	 * 状态：有效
	 */
	public static final Integer STATUS_VALID = 1;

	/**
	 * 状态：无效
	 */
	public static final Integer STATUS_INVALID = 2;

	/**
	 * 默认页码
	 */
	public static final Integer DEFAULT_PAGE_NUM = 1;

	/**
	 * 默认每页数量
	 */
	public static final Integer DEFAULT_PAGE_SIZE = 10;

	/**
	 * Token前缀
	 */
	public static final String TOKEN_PREFIX = "Bearer ";

	/**
	 * Token请求头
	 */
	public static final String TOKEN_HEADER = "Authorization";

	/**
	 * 用户信息Redis Key前缀
	 */
	public static final String REDIS_USER_PREFIX = "cloudwaer:user:";

	/**
	 * 权限信息Redis Key前缀
	 */
	public static final String REDIS_PERMISSION_PREFIX = "cloudwaer:permission:";

	/**
	 * 客户端标识请求头（Token 与客户端绑定校验）
	 */
	public static final String CLIENT_ID_HEADER = "X-Client-Id";

	/**
	 * 客户端：管理后台
	 */
	public static final String CLIENT_ADMIN = "admin";

	/**
	 * 客户端：博客前台
	 */
	public static final String CLIENT_BLOG = "blog";

	/**
	 * MQ：网关动态路由刷新事件（fanout 交换机；各网关实例匿名队列绑定，消费后失效缓存并重载路由）
	 */
	public static final String MQ_GATEWAY_ROUTE_REFRESH_EXCHANGE = "cloudwaer.gateway.route.refresh";

	/**
	 * MQ：网关拉取路由失败上报（持久化队列；admin 消费后广播刷新事件，网关重拉）
	 */
	public static final String MQ_GATEWAY_ROUTE_PULL_FAILED_QUEUE = "cloudwaer.gateway.route.pull-failed";

	/**
	 * MQ：全局设置发布广播（fanout 交换机；各服务实例匿名队列绑定，消费后刷新设置快照）
	 */
	public static final String MQ_SETTING_REFRESH_EXCHANGE = "cloudwaer.setting.refresh";

}
