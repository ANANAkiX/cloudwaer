package com.cloudwaer.job.serve.config;

import com.cloudwaer.common.core.util.SecurityContextUtil;
import com.cloudwaer.job.serve.core.model.XxlJobUser;

/**
 * 当前登录用户适配：把 cloudwaer 的 JWT 登录态映射成上游需要的 XxlJobUser。
 *
 * <p>
 * 上游自带「普通用户/管理员 + 执行器 ID 白名单」的粗粒度模型，这里统一按管理员处理——
 * 实际能不能操作由 cloudwaer 的 {@code job:*} 权限码在 PermissionAuthorizationFilter 里判定，
 * 不再维护第二套执行器级白名单。
 * </p>
 *
 * @author cloudwaer
 */
public final class JobCurrentUser {

	private JobCurrentUser() {
	}

	public static XxlJobUser current() {
		XxlJobUser user = new XxlJobUser();
		String username = SecurityContextUtil.getCurrentUsername();
		user.setUsername(username != null ? username : "cloudwaer");
		user.setRole(1);
		return user;
	}

}
