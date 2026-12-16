package com.cloudwaer.admin.api.feign;

import com.cloudwaer.admin.api.dto.GatewayRouteDTO;
import com.cloudwaer.admin.api.dto.OauthBindDTO;
import com.cloudwaer.admin.api.dto.OauthBindingDTO;
import com.cloudwaer.admin.api.dto.OauthProviderDTO;
import com.cloudwaer.admin.api.dto.OauthRegisterDTO;
import com.cloudwaer.admin.api.dto.RegisterDTO;
import com.cloudwaer.admin.api.dto.RouteDTO;
import com.cloudwaer.admin.api.dto.SendMessageDTO;
import com.cloudwaer.admin.api.dto.UserDTO;
import com.cloudwaer.common.core.result.Result;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * AdminFeignClient 降级实现（Sentinel 熔断/限流或下游不可用时快速失败）。
 * <p>
 * 一律返回失败 Result，由各调用方按既有逻辑兜底（登录报账号错误、站内信只记日志等）， 不返回伪造数据。
 */
@Component
public class AdminFeignClientFallback implements AdminFeignClient {

	private static final String USER_UNAVAILABLE = "用户服务暂不可用，请稍后重试";

	private static final String MSG_UNAVAILABLE = "消息服务暂不可用，请稍后重试";

	private static final String OAUTH_UNAVAILABLE = "第三方登录服务暂不可用，请稍后重试";

	private static final String COMMON_UNAVAILABLE = "服务暂不可用，请稍后重试";

	@Override
	public Result<UserDTO> getUserByUsername(String username) {
		return Result.fail(USER_UNAVAILABLE);
	}

	@Override
	public Result<List<RouteDTO>> getRoutesByUserId(Long userId) {
		return Result.fail(COMMON_UNAVAILABLE);
	}

	@Override
	public Result<List<String>> getPermissionsByUserId(Long userId) {
		return Result.fail(COMMON_UNAVAILABLE);
	}

	@Override
	public Result<List<GatewayRouteDTO>> getAllGatewayRoutes() {
		return Result.fail(COMMON_UNAVAILABLE);
	}

	@Override
	public Result<UserDTO> getUserByEmail(String email) {
		return Result.fail(USER_UNAVAILABLE);
	}

	@Override
	public Result<List<String>> getUsernamesByRoleIds(List<Long> roleIds) {
		return Result.fail(USER_UNAVAILABLE);
	}

	@Override
	public Result<Boolean> registerUser(RegisterDTO registerDTO) {
		return Result.fail(USER_UNAVAILABLE);
	}

	@Override
	public Result<Boolean> sendMessage(SendMessageDTO dto) {
		return Result.fail(MSG_UNAVAILABLE);
	}

	@Override
	public Result<OauthProviderDTO> getOauthProvider(String providerType) {
		return Result.fail(OAUTH_UNAVAILABLE);
	}

	@Override
	public Result<UserDTO> getUserByOauth(String providerType, String providerUserId) {
		return Result.fail(OAUTH_UNAVAILABLE);
	}

	@Override
	public Result<UserDTO> registerOauthUser(OauthRegisterDTO dto) {
		return Result.fail(OAUTH_UNAVAILABLE);
	}

	@Override
	public Result<Boolean> bindOauthUser(OauthBindDTO dto) {
		return Result.fail(OAUTH_UNAVAILABLE);
	}

	@Override
	public Result<Boolean> unbindOauthUser(Long userId, String providerType) {
		return Result.fail(OAUTH_UNAVAILABLE);
	}

	@Override
	public Result<List<OauthBindingDTO>> listOauthBindings(Long userId) {
		return Result.fail(OAUTH_UNAVAILABLE);
	}

}
