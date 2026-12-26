package com.cloudwaer.blog.serve.task;

import com.cloudwaer.blog.serve.service.BlogTopicService;
import com.cloudwaer.common.job.JobFallback;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 博客热度兜底重算（交互时已增量刷新；定时全量校准）
 *
 * @author cloudwaer
 */
@Slf4j
@Component
public class BlogHeatTask {

	@Autowired
	private BlogTopicService blogTopicService;

	@Autowired
	private JobFallback jobFallback;

	/**
	 * XXL-JOB 调度入口（调度中心任务配置 JobHandler=blogHeatRefreshHandler）
	 */
	@XxlJob("blogHeatRefreshHandler")
	public void refreshArticleHeatByJob() {
		doRefreshArticleHeat();
	}

	/**
	 * 每小时 15 分刷新已发布文章热度。 调度中心可用时让位给 XXL-JOB；不可用（未配置/挂了）时本地兜底， 定时任务不中断。
	 */
	@Scheduled(cron = "0 15 * * * ?")
	public void refreshArticleHeat() {
		jobFallback.run("blogHeatRefresh", 600, this::doRefreshArticleHeat);
	}

	private void doRefreshArticleHeat() {
		try {
			int n = blogTopicService.refreshArticleHeat();
			log.info("文章热度定时刷新完成: {} 条", n);
		}
		catch (Exception e) {
			log.error("文章热度定时刷新失败", e);
		}
	}

}
