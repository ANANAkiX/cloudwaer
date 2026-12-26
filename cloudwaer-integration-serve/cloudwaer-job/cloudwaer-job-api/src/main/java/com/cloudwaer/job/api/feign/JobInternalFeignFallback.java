package com.cloudwaer.job.api.feign;

import com.cloudwaer.common.core.result.Result;
import com.cloudwaer.job.api.dto.OnceJobDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 调度中心内部接口降级实现：返回失败，由调用方自行兜底（业务主链路不受影响）。
 *
 * @author cloudwaer
 */
@Slf4j
@Component
public class JobInternalFeignFallback implements JobInternalFeignClient {

	@Override
	public Result<Boolean> upsert(OnceJobDTO job) {
		log.warn("[job] 调度中心不可用，一次性任务未登记: bizKey={}", job != null ? job.getBizKey() : null);
		return Result.fail("调度中心不可用");
	}

	@Override
	public Result<Boolean> disable(String bizKey) {
		log.warn("[job] 调度中心不可用，停用一次性任务失败: bizKey={}", bizKey);
		return Result.fail("调度中心不可用");
	}

	@Override
	public Result<Boolean> remove(String bizKey) {
		log.warn("[job] 调度中心不可用，删除一次性任务失败: bizKey={}", bizKey);
		return Result.fail("调度中心不可用");
	}

}
