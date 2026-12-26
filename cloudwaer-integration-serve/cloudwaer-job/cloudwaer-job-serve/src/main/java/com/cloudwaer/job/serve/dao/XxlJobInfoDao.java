package com.cloudwaer.job.serve.dao;

import com.cloudwaer.job.serve.core.model.XxlJobInfo;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Date;
import java.util.List;


/**
 * job info
 * @author xuxueli 2016-1-12 18:03:45
 */
@Mapper
public interface XxlJobInfoDao {

	public List<XxlJobInfo> pageList(@Param("offset") int offset,
									 @Param("pagesize") int pagesize,
									 @Param("jobGroup") int jobGroup,
									 @Param("triggerStatus") int triggerStatus,
									 @Param("jobDesc") String jobDesc,
									 @Param("executorHandler") String executorHandler,
									 @Param("author") String author,
									 @Param("excludeOnce") boolean excludeOnce);
	public int pageListCount(@Param("offset") int offset,
							 @Param("pagesize") int pagesize,
							 @Param("jobGroup") int jobGroup,
							 @Param("triggerStatus") int triggerStatus,
							 @Param("jobDesc") String jobDesc,
							 @Param("executorHandler") String executorHandler,
							 @Param("author") String author,
							 @Param("excludeOnce") boolean excludeOnce);
	
	public int save(XxlJobInfo info);

	public XxlJobInfo loadById(@Param("id") int id);
	
	public int update(XxlJobInfo xxlJobInfo);
	
	public int delete(@Param("id") long id);

	public List<XxlJobInfo> getJobsByGroup(@Param("jobGroup") int jobGroup);

	public int findAllCount();

	/**
	 * find schedule job, limit "trigger_status = 1"
	 *
	 * @param maxNextTime
	 * @param pagesize
	 * @return
	 */
	public List<XxlJobInfo> scheduleJobQuery(@Param("maxNextTime") long maxNextTime, @Param("pagesize") int pagesize );

	/**
	 * update schedule job
	 *
	 * 	1、can only update "trigger_status = 1", Avoid stopping tasks from being opened
	 * 	2、valid "triggerStatus gte 0", filter illegal state
	 *
	 * @param xxlJobInfo
	 * @return
	 */
	public int scheduleUpdate(XxlJobInfo xxlJobInfo);

	/**
	 * 已停用且超过保留期的一次性任务记录（glue_remark=once-job）
	 */
	@Select("SELECT id FROM job_info WHERE glue_remark = 'once-job' AND trigger_status = 0 "
			+ "AND IFNULL(update_time, add_time) < #{before} ORDER BY id LIMIT #{limit}")
	List<Integer> findExpiredOnceJobIds(@Param("before") Date before, @Param("limit") int limit);

	/**
	 * 删除单条已停用的一次性任务记录（带状态与标记兜底，避免误删业务常规任务）
	 */
	@Delete("DELETE FROM job_info WHERE id = #{id} AND glue_remark = 'once-job' AND trigger_status = 0")
	int deleteExpiredOnceJob(@Param("id") int id);

}
