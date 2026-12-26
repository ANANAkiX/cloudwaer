package com.cloudwaer.job.serve.controller;

import com.cloudwaer.job.serve.core.exception.XxlJobException;
import com.cloudwaer.common.core.annotation.PermissionCode;
import com.cloudwaer.job.serve.config.JobCurrentUser;
import com.cloudwaer.job.serve.core.model.XxlJobGroup;
import com.cloudwaer.job.serve.core.model.XxlJobInfo;
import com.cloudwaer.job.serve.core.model.XxlJobUser;
import com.cloudwaer.job.serve.core.route.ExecutorRouteStrategyEnum;
import com.cloudwaer.job.serve.core.scheduler.MisfireStrategyEnum;
import com.cloudwaer.job.serve.core.scheduler.ScheduleTypeEnum;
import com.cloudwaer.job.serve.core.thread.JobScheduleHelper;
import com.cloudwaer.job.serve.core.util.I18nUtil;
import com.cloudwaer.job.serve.dao.XxlJobGroupDao;
import com.cloudwaer.job.serve.service.XxlJobService;
import com.xxl.job.core.biz.model.ReturnT;
import com.xxl.job.core.enums.ExecutorBlockStrategyEnum;
import com.xxl.job.core.glue.GlueTypeEnum;
import com.xxl.job.core.util.DateUtil;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.*;

/**
 * index controller
 * @author xuxueli 2015-12-19 16:13:16
 */
@Controller
@RequestMapping("/jobinfo")
public class JobInfoController {
	private static Logger logger = LoggerFactory.getLogger(JobInfoController.class);

	@Resource
	private XxlJobGroupDao xxlJobGroupDao;
	@Resource
	private XxlJobService xxlJobService;
	
@RequestMapping("/pageList")
	@ResponseBody
	@PermissionCode("job:info:list")
	public Map<String, Object> pageList(@RequestParam(value = "start", required = false, defaultValue = "0") int start,
										@RequestParam(value = "length", required = false, defaultValue = "10") int length,
										@RequestParam("jobGroup") int jobGroup,
										@RequestParam("triggerStatus") int triggerStatus,
										@RequestParam("jobDesc") String jobDesc,
										@RequestParam("executorHandler") String executorHandler,
										@RequestParam("author") String author,
										@RequestParam(value = "includeOnce", required = false, defaultValue = "false") boolean includeOnce) {
		
		return xxlJobService.pageList(start, length, jobGroup, triggerStatus, jobDesc, executorHandler, author, includeOnce);
	}
	
	@RequestMapping("/add")
	@ResponseBody
	@PermissionCode("job:info:save")
	public ReturnT<String> add(HttpServletRequest request, XxlJobInfo jobInfo) {
		// valid permission

		// opt
		XxlJobUser loginUser = JobCurrentUser.current();
		return xxlJobService.add(jobInfo, loginUser);
	}
	
	@RequestMapping("/update")
	@ResponseBody
	@PermissionCode("job:info:update")
	public ReturnT<String> update(HttpServletRequest request, XxlJobInfo jobInfo) {
		// valid permission

		// opt
		XxlJobUser loginUser = JobCurrentUser.current();
		return xxlJobService.update(jobInfo, loginUser);
	}
	
	@RequestMapping("/remove")
	@ResponseBody
	@PermissionCode("job:info:remove")
	public ReturnT<String> remove(@RequestParam("id") int id) {
		return xxlJobService.remove(id);
	}
	
	@RequestMapping("/stop")
	@ResponseBody
	@PermissionCode("job:info:operate")
	public ReturnT<String> pause(@RequestParam("id") int id) {
		return xxlJobService.stop(id);
	}
	
	@RequestMapping("/start")
	@ResponseBody
	@PermissionCode("job:info:operate")
	public ReturnT<String> start(@RequestParam("id") int id) {
		return xxlJobService.start(id);
	}
	
	@RequestMapping("/trigger")
	@ResponseBody
	@PermissionCode("job:info:operate")
	public ReturnT<String> triggerJob(HttpServletRequest request,
									  @RequestParam("id") int id,
									  @RequestParam("executorParam") String executorParam,
									  @RequestParam("addressList") String addressList) {

		// login user
		XxlJobUser loginUser = JobCurrentUser.current();
		// trigger
		return xxlJobService.trigger(loginUser, id, executorParam, addressList);
	}

	@RequestMapping("/nextTriggerTime")
	@ResponseBody
	@PermissionCode("job:info:list")
	public ReturnT<List<String>> nextTriggerTime(@RequestParam("scheduleType") String scheduleType,
												 @RequestParam("scheduleConf") String scheduleConf) {

		XxlJobInfo paramXxlJobInfo = new XxlJobInfo();
		paramXxlJobInfo.setScheduleType(scheduleType);
		paramXxlJobInfo.setScheduleConf(scheduleConf);

		List<String> result = new ArrayList<>();
		try {
			Date lastTime = new Date();
			for (int i = 0; i < 5; i++) {
				lastTime = JobScheduleHelper.generateNextValidTime(paramXxlJobInfo, lastTime);
				if (lastTime != null) {
					result.add(DateUtil.formatDateTime(lastTime));
				} else {
					break;
				}
			}
		} catch (Exception e) {
			logger.error("nextTriggerTime error. scheduleType = {}, scheduleConf= {}", scheduleType, scheduleConf, e);
			return new ReturnT<List<String>>(ReturnT.FAIL_CODE, (I18nUtil.getString("schedule_type")+I18nUtil.getString("system_unvalid")) + e.getMessage());
		}
		return new ReturnT<List<String>>(result);

	}
	
}
