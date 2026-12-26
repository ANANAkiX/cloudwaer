package com.cloudwaer.job.serve.config;

import com.cloudwaer.common.core.result.Result;
import com.xxl.job.core.biz.model.ReturnT;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.util.Map;

/**
 * 统一出参适配：把上游 xxl-job 的 ReturnT / 分页 Map 收敛成 cloudwaer 的 Result。
 *
 * <p>
 * 这样上游 68 个类的接口签名一行不用改，cloudwaer-ui 的 request.ts 拿到的就是平台标准结构
 * {@code {code, message, data}}。分页接口（pageList）的 recordsTotal / data 等字段原样放进 data。
 * </p>
 *
 * @author cloudwaer
 */
@RestControllerAdvice(basePackages = "com.cloudwaer.job.serve.controller")
public class JobResultAdvice implements ResponseBodyAdvice<Object> {

	@Override
	public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
		return !Result.class.isAssignableFrom(returnType.getParameterType());
	}

	@Override
	public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType selectedContentType,
			Class<? extends HttpMessageConverter<?>> selectedConverterType, ServerHttpRequest request,
			ServerHttpResponse response) {
		if (body instanceof Result) {
			return body;
		}
		if (body instanceof ReturnT<?> returnT) {
			if (returnT.getCode() == ReturnT.SUCCESS_CODE) {
				return Result.success(returnT.getContent());
			}
			// 上游部分失败分支只带 code 不带 msg，兜底文案避免前端只显示“操作失败”
			String message = returnT.getMsg() != null ? returnT.getMsg() : "调度中心返回失败（code=" + returnT.getCode() + "）";
			return Result.fail(returnT.getCode(), message);
		}
		if (body instanceof Map<?, ?>) {
			return Result.success(body);
		}
		return Result.success(body);
	}

}
