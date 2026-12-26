package com.cloudwaer.job.api.feign;

import com.cloudwaer.common.core.result.Result;
import com.cloudwaer.job.api.dto.OnceJobDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 调度中心内部接口：一次性任务维护。
 *
 * <p>
 * 仅允许内部调用（服务端 {@code @PermissionCode(enable=false)}，需带 {@code X-Internal-Call: true}）。
 * </p>
 *
 * @author cloudwaer
 */
@FeignClient(name = "cloudwaer-job-serve", path = "/job/internal/once", fallback = JobInternalFeignFallback.class)
public interface JobInternalFeignClient {

	/**
	 * 按 bizKey 新建或更新一次性任务（到点执行一次）
	 */
	@PostMapping("/upsert")
	Result<Boolean> upsert(@RequestBody OnceJobDTO job);

	/**
	 * 停用一次性任务（保留记录）
	 */
	@PostMapping("/disable")
	Result<Boolean> disable(@RequestParam("bizKey") String bizKey);

	/**
	 * 删除一次性任务
	 */
	@PostMapping("/remove")
	Result<Boolean> remove(@RequestParam("bizKey") String bizKey);

}
