package com.cloudwaer.job.serve.controller;

import com.cloudwaer.common.core.annotation.PermissionCode;
import com.cloudwaer.job.serve.service.XxlJobService;
import com.xxl.job.core.biz.model.ReturnT;
import jakarta.annotation.Resource;
import org.springframework.beans.propertyeditors.CustomDateEditor;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Map;

/**
 * 调度概览接口（页面已迁移至 cloudwaer-ui，本控制器只保留 JSON 接口）
 *
 * @author xuxueli 2015-12-19 16:13:16
 */
@RestController
public class IndexController {

	@Resource
	private XxlJobService xxlJobService;

	@RequestMapping("/chartInfo")
	@ResponseBody
	@PermissionCode("job:dashboard:view")
	public ReturnT<Map<String, Object>> chartInfo(@RequestParam("startDate") Date startDate,
			@RequestParam("endDate") Date endDate) {
		return xxlJobService.chartInfo(startDate, endDate);
	}

	/**
	 * 调度概览：统计 + 任务列表（含最近一次执行结果）
	 */
	@RequestMapping("/dashboard/overview")
	@ResponseBody
	@PermissionCode("job:dashboard:view")
	public Map<String, Object> overview(
			@RequestParam(value = "includeOnce", required = false, defaultValue = "false") boolean includeOnce) {
		return xxlJobService.overview(includeOnce);
	}

	@InitBinder
	public void initBinder(WebDataBinder binder) {
		SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
		dateFormat.setLenient(false);
		binder.registerCustomEditor(Date.class, new CustomDateEditor(dateFormat, true));
	}

}
