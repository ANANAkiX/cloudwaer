package com.cloudwaer.job.serve.controller;

import com.cloudwaer.common.core.annotation.PermissionCode;
import com.cloudwaer.common.core.result.Result;
import com.cloudwaer.job.serve.core.conf.XxlJobAdminConfig;
import com.cloudwaer.job.serve.core.model.XxlJobGroup;
import com.cloudwaer.job.serve.dao.XxlJobGroupDao;
import com.xxl.job.core.biz.model.ReturnT;
import com.xxl.job.core.util.GsonTool;
import com.xxl.job.core.util.XxlJobRemotingUtil;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 执行器 JobHandler 名单上报与查询。
 *
 * <p>
 * 上游 core 没有「列举 handler」的接口，故由执行器（cloudwaer-common-job 的 {@code JobHandlerReporter}）
 * 在就绪/重试/收到调度中心上线事件时把 {@code @XxlJob} 名单 POST 到这里，存在内存注册表里；
 * 前端「JobHandler」下拉通过 {@code /jobhandler/list} 查询。
 * </p>
 *
 * <p>
 * 上报接口与其它执行器回调一致：不加 RBAC（执行器没有用户 Token），仅校验 accessToken。
 * </p>
 *
 * @author cloudwaer
 */
@RestController
public class JobHandlerApiController {

	private static final Logger LOG = LoggerFactory.getLogger(JobHandlerApiController.class);

	/** appname → handler 名单 */
	private static final Map<String, HandlerReport> REGISTRY = new ConcurrentHashMap<>();

	@Resource
	private XxlJobGroupDao xxlJobGroupDao;

	/**
	 * 执行器上报 handler 名单
	 */
	@PostMapping("/api/handlers/report")
	public ReturnT<String> report(HttpServletRequest request, @RequestBody(required = false) String data) {
		if (!"POST".equalsIgnoreCase(request.getMethod())) {
			return new ReturnT<>(ReturnT.FAIL_CODE, "invalid request, HttpMethod not support.");
		}
		String accessToken = XxlJobAdminConfig.getAdminConfig().getAccessToken();
		if (accessToken != null && !accessToken.trim().isEmpty()
				&& !accessToken.equals(request.getHeader(XxlJobRemotingUtil.XXL_JOB_ACCESS_TOKEN))) {
			return new ReturnT<>(ReturnT.FAIL_CODE, "The access token is wrong.");
		}
		HandlerReportParam param = GsonTool.fromJson(data, HandlerReportParam.class);
		if (param == null || param.getAppname() == null || param.getAppname().trim().isEmpty()) {
			return new ReturnT<>(ReturnT.FAIL_CODE, "invalid request, appname is empty.");
		}
		List<String> handlers = param.getHandlers() == null ? new ArrayList<>() : param.getHandlers();
		REGISTRY.put(param.getAppname().trim(), new HandlerReport(handlers));
		LOG.info("[job] 收到执行器 handler 上报: appname={}, handlers={}", param.getAppname(), handlers);
		return ReturnT.SUCCESS;
	}

	/**
	 * 按执行器组查询可选 JobHandler（前端下拉数据源）
	 */
	@GetMapping("/jobhandler/list")
	@PermissionCode("job:info:list")
	public Result<List<String>> list(@RequestParam("jobGroup") int jobGroup) {
		XxlJobGroup group = xxlJobGroupDao.load(jobGroup);
		if (group == null || group.getAppname() == null) {
			return Result.success(Collections.emptyList());
		}
		HandlerReport report = REGISTRY.get(group.getAppname());
		if (report == null) {
			return Result.success(Collections.emptyList());
		}
		return Result.success(new ArrayList<>(report.handlers()));
	}

	private record HandlerReport(List<String> handlers) {
	}

	/**
	 * 上报报文
	 */
	public static class HandlerReportParam {

		private String appname;

		private List<String> handlers;

		public String getAppname() {
			return appname;
		}

		public void setAppname(String appname) {
			this.appname = appname;
		}

		public List<String> getHandlers() {
			return handlers;
		}

		public void setHandlers(List<String> handlers) {
			this.handlers = handlers;
		}

	}

}
