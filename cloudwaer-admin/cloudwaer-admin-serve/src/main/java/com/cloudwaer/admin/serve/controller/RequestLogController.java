package com.cloudwaer.admin.serve.controller;

import com.cloudwaer.admin.serve.entity.RequestLog;
import com.cloudwaer.admin.serve.service.RequestLogService;
import com.cloudwaer.common.core.annotation.PermissionCode;
import com.cloudwaer.common.core.dto.PageResult;
import com.cloudwaer.common.core.result.Result;
import com.cloudwaer.common.log.store.model.LogQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

/**
 * 请求日志查询 / 导出
 */
@RestController
@RequestMapping("/admin/request-log")
@RequiredArgsConstructor
@Tag(name = "RequestLog", description = "Request log query APIs")
public class RequestLogController {

	private static final String[] EXPORT_HEADERS = { "请求时间", "服务", "IP", "HTTP方法", "请求路径", "类名", "方法名", "级别", "是否成功",
			"错误信息" };

	private final RequestLogService requestLogService;

	@GetMapping("/page")
	@PermissionCode("requestlog:record:view")
	@Operation(summary = "Page request logs")
	public Result<PageResult<RequestLog>> page(@RequestParam(value = "current", defaultValue = "1") Long current,
			@RequestParam(value = "size", defaultValue = "10") Long size,
			@RequestParam(value = "service", required = false) String service,
			@RequestParam(value = "level", required = false) String level,
			@RequestParam(value = "keyword", required = false) String keyword,
			@RequestParam(value = "startTime", required = false) Long startTime,
			@RequestParam(value = "endTime", required = false) Long endTime) {
		return Result
			.success(requestLogService.page(buildQuery(current, size, service, level, keyword, startTime, endTime)));
	}

	@GetMapping("/services")
	@PermissionCode("requestlog:record:view")
	@Operation(summary = "Distinct service names")
	public Result<List<String>> services() {
		return Result.success(requestLogService.services());
	}

	@GetMapping("/export")
	@PermissionCode("requestlog:record:export")
	@Operation(summary = "Export request logs as xlsx")
	public void export(@RequestParam(value = "service", required = false) String service,
			@RequestParam(value = "level", required = false) String level,
			@RequestParam(value = "keyword", required = false) String keyword,
			@RequestParam(value = "startTime", required = false) Long startTime,
			@RequestParam(value = "endTime", required = false) Long endTime, HttpServletResponse response)
			throws Exception {
		List<RequestLog> rows = requestLogService
			.export(buildQuery(1L, 10L, service, level, keyword, startTime, endTime));

		SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
		String filename = "request-log-" + new SimpleDateFormat("yyyyMMddHHmmss").format(new Date()) + ".xlsx";
		response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
		response.setHeader("Content-Disposition",
				"attachment; filename*=UTF-8''" + URLEncoder.encode(filename, StandardCharsets.UTF_8));

		try (XSSFWorkbook wb = new XSSFWorkbook()) {
			Sheet sheet = wb.createSheet("请求日志");
			Row header = sheet.createRow(0);
			for (int i = 0; i < EXPORT_HEADERS.length; i++) {
				header.createCell(i).setCellValue(EXPORT_HEADERS[i]);
			}
			int rowIdx = 1;
			for (RequestLog r : rows) {
				Row row = sheet.createRow(rowIdx++);
				row.createCell(0).setCellValue(r.getCreateTime() == null ? "" : df.format(r.getCreateTime()));
				row.createCell(1).setCellValue(nvl(r.getService()));
				row.createCell(2).setCellValue(nvl(r.getIp()));
				row.createCell(3).setCellValue(nvl(r.getHttpMethod()));
				row.createCell(4).setCellValue(nvl(r.getUri()));
				row.createCell(5).setCellValue(nvl(r.getClassName()));
				row.createCell(6).setCellValue(nvl(r.getMethodName()));
				row.createCell(7).setCellValue(nvl(r.getLevel()));
				row.createCell(8).setCellValue(Boolean.TRUE.equals(r.getSuccess()) ? "是" : "否");
				row.createCell(9).setCellValue(nvl(r.getError()));
			}
			for (int i = 0; i < EXPORT_HEADERS.length; i++) {
				sheet.autoSizeColumn(i);
			}
			wb.write(response.getOutputStream());
		}
	}

	private static LogQuery buildQuery(Long current, Long size, String service, String level, String keyword,
			Long startTime, Long endTime) {
		LogQuery query = new LogQuery();
		query.setCurrent(current);
		query.setSize(size);
		query.setService(service);
		query.setLevel(level);
		query.setKeyword(keyword);
		query.setStartTime(startTime);
		query.setEndTime(endTime);
		return query;
	}

	private static String nvl(String s) {
		return s == null ? "" : s;
	}

}
