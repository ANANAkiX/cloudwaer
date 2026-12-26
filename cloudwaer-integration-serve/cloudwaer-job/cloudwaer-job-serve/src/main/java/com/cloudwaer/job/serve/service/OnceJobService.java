package com.cloudwaer.job.serve.service;

import com.cloudwaer.job.api.dto.OnceJobDTO;
import com.cloudwaer.job.serve.core.model.XxlJobGroup;
import com.cloudwaer.job.serve.core.model.XxlJobInfo;
import com.cloudwaer.job.serve.dao.XxlJobGroupDao;
import com.cloudwaer.job.serve.dao.XxlJobInfoDao;
import com.cloudwaer.job.serve.util.OnceCron;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Objects;

/**
 * 一次性任务维护（业务侧按时间点排一次执行）。
 *
 * <p>
 * 定位方式：{@code job_desc} 直接存业务键 bizKey（如 {@code wf-task-timeout-xxx}），
 * 按 bizKey 精确查找后决定「更新」还是「新建」，保证业务重复提交不会产生重复任务。
 * 触发时间用含年份的 Quartz cron 表达，只命中一次；执行后由业务 handler 自行停用。
 * </p>
 *
 * @author cloudwaer
 */
@Service
public class OnceJobService {

	private static final Logger log = LoggerFactory.getLogger(OnceJobService.class);

	/** bizKey 长度上限（job_desc 是 varchar(255)） */
	private static final int MAX_BIZ_KEY_LEN = 200;

	private final XxlJobInfoDao xxlJobInfoDao;

	private final XxlJobGroupDao xxlJobGroupDao;

	public OnceJobService(XxlJobInfoDao xxlJobInfoDao, XxlJobGroupDao xxlJobGroupDao) {
		this.xxlJobInfoDao = xxlJobInfoDao;
		this.xxlJobGroupDao = xxlJobGroupDao;
	}

	/**
	 * 新建或更新一次性任务
	 */
	public boolean upsert(OnceJobDTO dto) {
		validate(dto);
		XxlJobGroup group = findGroup(dto.getAppname());
		if (group == null) {
			throw new IllegalArgumentException("执行器未注册: " + dto.getAppname());
		}
		String cron = OnceCron.of(dto.getTriggerTime());
		long nextTime = dto.getTriggerTime().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();

		XxlJobInfo exist = findByBizKey(group.getId(), dto.getBizKey());
		if (exist != null) {
			exist.setExecutorHandler(dto.getHandler());
			exist.setExecutorParam(dto.getParam() == null ? "" : dto.getParam());
			exist.setScheduleType("CRON");
			exist.setScheduleConf(cron);
			exist.setTriggerStatus(1);
			exist.setTriggerNextTime(nextTime);
			exist.setUpdateTime(new Date());
			xxlJobInfoDao.update(exist);
			log.info("[job] 更新一次性任务: bizKey={}, cron={}", dto.getBizKey(), cron);
			return true;
		}

		XxlJobInfo info = new XxlJobInfo();
		info.setJobGroup(group.getId());
		info.setJobDesc(dto.getBizKey());
		info.setAddTime(new Date());
		info.setUpdateTime(new Date());
		info.setAuthor("system");
		info.setAlarmEmail("");
		info.setScheduleType("CRON");
		info.setScheduleConf(cron);
		info.setMisfireStrategy("DO_NOTHING");
		info.setExecutorRouteStrategy("FIRST");
		info.setExecutorHandler(dto.getHandler());
		info.setExecutorParam(dto.getParam() == null ? "" : dto.getParam());
		info.setExecutorBlockStrategy("SERIAL_EXECUTION");
		info.setExecutorTimeout(0);
		info.setExecutorFailRetryCount(0);
		info.setGlueType("BEAN");
		info.setGlueRemark("once-job");
		info.setTriggerStatus(1);
		info.setTriggerLastTime(0L);
		info.setTriggerNextTime(nextTime);
		xxlJobInfoDao.save(info);
		log.info("[job] 新建一次性任务: bizKey={}, cron={}, appname={}", dto.getBizKey(), cron, dto.getAppname());
		return true;
	}

	/**
	 * 停用（保留记录，便于在控制台看到历史）
	 */
	public boolean disable(String bizKey) {
		List<XxlJobInfo> matched = findAllByBizKey(bizKey);
		if (matched.isEmpty()) {
			return true;
		}
		for (XxlJobInfo info : matched) {
			info.setTriggerStatus(0);
			info.setUpdateTime(new Date());
			xxlJobInfoDao.update(info);
		}
		log.info("[job] 停用一次性任务: bizKey={}, count={}", bizKey, matched.size());
		return true;
	}

	/**
	 * 删除
	 */
	public boolean remove(String bizKey) {
		List<XxlJobInfo> matched = findAllByBizKey(bizKey);
		for (XxlJobInfo info : matched) {
			xxlJobInfoDao.delete(info.getId());
		}
		log.info("[job] 删除一次性任务: bizKey={}, count={}", bizKey, matched.size());
		return true;
	}

	private void validate(OnceJobDTO dto) {
		if (dto == null || dto.getBizKey() == null || dto.getBizKey().isBlank()) {
			throw new IllegalArgumentException("bizKey 不能为空");
		}
		if (dto.getBizKey().length() > MAX_BIZ_KEY_LEN) {
			throw new IllegalArgumentException("bizKey 过长");
		}
		if (dto.getTriggerTime() == null) {
			throw new IllegalArgumentException("triggerTime 不能为空");
		}
		if (dto.getTriggerTime().isBefore(LocalDateTime.now())) {
			throw new IllegalArgumentException("triggerTime 不能早于当前时间");
		}
		if (dto.getHandler() == null || dto.getHandler().isBlank()) {
			throw new IllegalArgumentException("handler 不能为空");
		}
	}

	/**
	 * 按 appname 找执行器组；不存在则自动登记（执行器已注册但控制台还没建组是常见状态）
	 */
	private XxlJobGroup findGroup(String appname) {
		if (appname == null || appname.isBlank()) {
			return null;
		}
		XxlJobGroup exist = xxlJobGroupDao.findAll()
			.stream()
			.filter(g -> appname.equals(g.getAppname()))
			.findFirst()
			.orElse(null);
		if (exist != null) {
			return exist;
		}
		XxlJobGroup group = new XxlJobGroup();
		group.setAppname(appname);
		// job_group.title 上游 DDL 是 varchar(12)，不能直接放 appname
		group.setTitle(appname.length() > 12 ? appname.substring(0, 12) : appname);
		group.setAddressType(0);
		group.setUpdateTime(new Date());
		xxlJobGroupDao.save(group);
		log.info("[job] 自动登记执行器组: appname={}", appname);
		return xxlJobGroupDao.findAll()
			.stream()
			.filter(g -> appname.equals(g.getAppname()))
			.findFirst()
			.orElse(null);
	}

	private XxlJobInfo findByBizKey(int jobGroup, String bizKey) {
		List<XxlJobInfo> list = xxlJobInfoDao.pageList(0, 50, jobGroup, -1, bizKey, "", "");
		return list.stream().filter(i -> Objects.equals(bizKey, i.getJobDesc())).findFirst().orElse(null);
	}

	private List<XxlJobInfo> findAllByBizKey(String bizKey) {
		if (bizKey == null || bizKey.isBlank()) {
			return List.of();
		}
		List<XxlJobInfo> list = xxlJobInfoDao.pageList(0, 50, -1, -1, bizKey, "", "");
		return list.stream().filter(i -> Objects.equals(bizKey, i.getJobDesc())).toList();
	}

}
