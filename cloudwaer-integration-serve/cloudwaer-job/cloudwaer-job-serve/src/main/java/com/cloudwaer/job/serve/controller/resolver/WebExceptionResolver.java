package com.cloudwaer.job.serve.controller.resolver;

import com.cloudwaer.common.core.result.Result;
import com.cloudwaer.job.serve.core.exception.XxlJobException;
import com.cloudwaer.job.serve.core.util.JacksonUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;

import java.io.IOException;

/**
 * 全局异常解析：统一输出 cloudwaer 的 Result 结构（页面已移除，不再走模板渲染分支）
 *
 * @author xuxueli 2016-1-6 19:22:18
 */
@Component
public class WebExceptionResolver implements HandlerExceptionResolver {

	private static final Logger logger = LoggerFactory.getLogger(WebExceptionResolver.class);

	@Override
	public ModelAndView resolveException(HttpServletRequest request, HttpServletResponse response, Object handler,
			Exception ex) {
		if (!(ex instanceof XxlJobException)) {
			logger.error("WebExceptionResolver:{}", ex);
		}
		try {
			response.setContentType("application/json;charset=utf-8");
			response.getWriter().print(JacksonUtil.writeValueAsString(Result.fail(ex.getMessage())));
		}
		catch (IOException e) {
			logger.error(e.getMessage(), e);
		}
		return new ModelAndView();
	}

}
