package com.cloudwaer.job.serve.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 调度概览聚合查询（只读）。
 *
 * <p>
 * 供 cloudwaer-ui「调度概览」页使用：任务/执行器/今日执行统计 + 任务列表最近一次执行结果。
 * 统计直接查 job_log / job_registry 实时值，不依赖 job_log_report 的日汇总（该表按天滚动，当天数据可能尚未落）。
 * </p>
 *
 * @author cloudwaer
 */
@Mapper
public interface JobOverviewDao {

	/**
	 * 任务维度统计：总数 / 运行中 / 已停止 / 内部一次性任务数
	 */
	@Select("SELECT COUNT(*) AS total, "
			+ "COALESCE(SUM(CASE WHEN trigger_status = 1 THEN 1 ELSE 0 END), 0) AS running, "
			+ "COALESCE(SUM(CASE WHEN trigger_status <> 1 THEN 1 ELSE 0 END), 0) AS stopped, "
			+ "COALESCE(SUM(CASE WHEN glue_remark = 'once-job' THEN 1 ELSE 0 END), 0) AS onceCount " + "FROM job_info")
	Map<String, Object> jobStats();

	/**
	 * 指定时刻之后（今日）的执行统计，handle_code：200 成功 / 500 失败 / 0 进行中
	 */
	@Select("SELECT COUNT(*) AS triggerCount, "
			+ "COALESCE(SUM(CASE WHEN handle_code = 200 THEN 1 ELSE 0 END), 0) AS successCount, "
			+ "COALESCE(SUM(CASE WHEN handle_code = 500 THEN 1 ELSE 0 END), 0) AS failCount, "
			+ "COALESCE(SUM(CASE WHEN handle_code = 0 THEN 1 ELSE 0 END), 0) AS runningCount "
			+ "FROM job_log WHERE trigger_time >= #{since}")
	Map<String, Object> logStats(@Param("since") Date since);

	/**
	 * 执行器统计：分组总数 + 在线实例数（registry 心跳在窗口内视为在线）
	 */
	@Select("SELECT (SELECT COUNT(*) FROM job_group) AS groupCount, "
			+ "(SELECT COUNT(DISTINCT registry_group) FROM job_registry WHERE update_time >= #{since}) AS onlineCount")
	Map<String, Object> executorStats(@Param("since") Date since);

	/**
	 * 按天聚合执行结果（实时查 job_log，不依赖 job_log_report 的日汇总）
	 */
	@Select("SELECT DATE(trigger_time) AS day, "
			+ "COALESCE(SUM(CASE WHEN handle_code = 200 THEN 1 ELSE 0 END), 0) AS sucCount, "
			+ "COALESCE(SUM(CASE WHEN handle_code = 500 THEN 1 ELSE 0 END), 0) AS failCount, "
			+ "COALESCE(SUM(CASE WHEN handle_code = 0 THEN 1 ELSE 0 END), 0) AS runningCount "
			+ "FROM job_log WHERE trigger_time >= #{since} GROUP BY DATE(trigger_time) ORDER BY day")
	List<Map<String, Object>> dayStats(@Param("since") Date since);

	/**
	 * 任务列表（含最近一次执行结果与下次触发时间）
	 */
	@Select("SELECT i.id AS id, i.job_group AS jobGroup, i.job_desc AS jobDesc, "
			+ "i.executor_handler AS executorHandler, i.trigger_status AS triggerStatus, "
			+ "i.trigger_next_time AS triggerNextTime, i.glue_remark AS glueRemark, g.title AS groupTitle, "
			+ "l.trigger_time AS lastTriggerTime, l.handle_code AS lastHandleCode, l.handle_time AS lastHandleTime, "
			+ "TIMESTAMPDIFF(SECOND, l.trigger_time, IFNULL(l.handle_time, NOW())) AS lastDuration "
			+ "FROM job_info i LEFT JOIN job_group g ON g.id = i.job_group "
			+ "LEFT JOIN job_log l ON l.id = "
			+ "(SELECT l2.id FROM job_log l2 WHERE l2.job_id = i.id ORDER BY l2.trigger_time DESC LIMIT 1) "
			+ "WHERE (#{includeOnce} = 1 OR i.glue_remark IS NULL OR i.glue_remark <> 'once-job') "
			+ "ORDER BY i.trigger_status DESC, i.id DESC LIMIT 200")
	List<Map<String, Object>> jobList(@Param("includeOnce") boolean includeOnce);

}
