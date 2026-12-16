package com.cloudwaer.admin.serve.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudwaer.admin.api.dto.SysMqConfigDTO;
import com.cloudwaer.admin.serve.entity.SysMqConfig;
import com.cloudwaer.admin.serve.mapper.SysMqConfigMapper;
import com.cloudwaer.admin.serve.service.SysMqConfigService;
import com.cloudwaer.common.core.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;

/**
 * MQ 连接配置服务实现
 *
 * @author cloudwaer
 */
@Slf4j
@Service
public class SysMqConfigServiceImpl extends ServiceImpl<SysMqConfigMapper, SysMqConfig> implements SysMqConfigService {

	private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
		.version(HttpClient.Version.HTTP_1_1)
		.connectTimeout(Duration.ofSeconds(5))
		.build();

	@Override
	public List<SysMqConfigDTO> listConfigs() {
		List<SysMqConfig> list = this.list(new LambdaQueryWrapper<SysMqConfig>().orderByDesc(SysMqConfig::getIsActive)
			.orderByDesc(SysMqConfig::getUpdateTime));
		return list.stream().map(this::toDTO).collect(Collectors.toList());
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void saveConfig(SysMqConfigDTO dto) {
		validate(dto, false);
		SysMqConfig entity = new SysMqConfig();
		BeanUtils.copyProperties(dto, entity);
		entity.setIsActive(dto.getIsActive() != null && dto.getIsActive() == 1 ? 1 : 0);
		if (entity.getIsActive() == 1) {
			clearActive();
		}
		this.save(entity);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void updateConfig(SysMqConfigDTO dto) {
		if (dto.getId() == null) {
			throw new BusinessException("配置ID不能为空");
		}
		SysMqConfig existing = this.getById(dto.getId());
		if (existing == null) {
			throw new BusinessException("配置不存在");
		}
		validate(dto, true);
		SysMqConfig entity = new SysMqConfig();
		BeanUtils.copyProperties(dto, entity);
		// 密码留空 = 不修改
		if (!StringUtils.hasText(dto.getPassword())) {
			entity.setPassword(existing.getPassword());
		}
		boolean willActive = dto.getIsActive() != null && dto.getIsActive() == 1;
		entity.setIsActive(willActive ? 1 : 0);
		if (willActive) {
			clearActive();
		}
		this.updateById(entity);
	}

	@Override
	public void deleteConfig(Long id) {
		if (id == null) {
			throw new BusinessException("配置ID不能为空");
		}
		this.removeById(id);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void activateConfig(Long id) {
		if (id == null) {
			throw new BusinessException("配置ID不能为空");
		}
		SysMqConfig existing = this.getById(id);
		if (existing == null) {
			throw new BusinessException("配置不存在");
		}
		clearActive();
		existing.setIsActive(1);
		this.updateById(existing);
	}

	@Override
	public String testConfig(SysMqConfigDTO dto) {
		SysMqConfig target;
		if (dto.getId() != null && !StringUtils.hasText(dto.getPassword())) {
			// 编辑态且未改密码：用库里保存的密码测
			target = this.getById(dto.getId());
			if (target == null) {
				throw new BusinessException("配置不存在");
			}
		}
		else {
			validate(dto, false);
			target = new SysMqConfig();
			BeanUtils.copyProperties(dto, target);
		}
		String base = normalizeUrl(target.getManagementUrl());
		HttpRequest request = HttpRequest.newBuilder()
			.uri(URI.create(base + "/api/overview"))
			.timeout(Duration.ofSeconds(5))
			.header("Authorization", basicAuth(target.getUsername(), target.getPassword()))
			.GET()
			.build();
		try {
			HttpResponse<String> resp = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
			if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
				return extractRabbitVersion(resp.body());
			}
			throw new BusinessException("连接失败（HTTP " + resp.statusCode() + "）：" + extractError(resp.body()));
		}
		catch (BusinessException e) {
			throw e;
		}
		catch (IOException | InterruptedException e) {
			if (e instanceof InterruptedException) {
				Thread.currentThread().interrupt();
			}
			throw new BusinessException("无法连接 " + base + "：" + e.getMessage());
		}
	}

	@Override
	public SysMqConfig getActiveConfig() {
		return this.getOne(new LambdaQueryWrapper<SysMqConfig>().eq(SysMqConfig::getIsActive, 1).last("LIMIT 1"));
	}

	// ---------- private ----------

	private void clearActive() {
		SysMqConfig patch = new SysMqConfig();
		patch.setIsActive(0);
		this.update(patch, new LambdaQueryWrapper<SysMqConfig>().eq(SysMqConfig::getIsActive, 1));
	}

	private void validate(SysMqConfigDTO dto, boolean isUpdate) {
		if (!StringUtils.hasText(dto.getName())) {
			throw new BusinessException("配置名称不能为空");
		}
		if (!StringUtils.hasText(dto.getManagementUrl())) {
			throw new BusinessException("Management 地址不能为空");
		}
		if (!StringUtils.hasText(dto.getUsername())) {
			throw new BusinessException("账号不能为空");
		}
		if (!isUpdate && !StringUtils.hasText(dto.getPassword())) {
			throw new BusinessException("密码不能为空");
		}
		// 地址格式预检
		normalizeUrl(dto.getManagementUrl());
	}

	private String normalizeUrl(String url) {
		String u = url.trim();
		if (!u.startsWith("http://") && !u.startsWith("https://")) {
			u = "http://" + u;
		}
		while (u.endsWith("/")) {
			u = u.substring(0, u.length() - 1);
		}
		if (!u.contains("://") || u.length() <= "http://".length()) {
			throw new BusinessException("Management 地址格式不正确");
		}
		return u;
	}

	private String basicAuth(String username, String password) {
		String raw = (username == null ? "" : username) + ":" + (password == null ? "" : password);
		return "Basic " + Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
	}

	private String extractRabbitVersion(String body) {
		// 粗提取，避免为一个字段引入完整反序列化
		int idx = body == null ? -1 : body.indexOf("\"rabbitmq_version\"");
		if (idx >= 0) {
			int colon = body.indexOf(':', idx);
			int start = body.indexOf('"', colon + 1);
			int end = start >= 0 ? body.indexOf('"', start + 1) : -1;
			if (start >= 0 && end > start) {
				return body.substring(start + 1, end);
			}
		}
		return "连接成功";
	}

	private String extractError(String body) {
		if (body == null || body.isBlank()) {
			return "无响应体";
		}
		for (String key : new String[] { "error", "reason", "message" }) {
			int idx = body.indexOf("\"" + key + "\"");
			if (idx >= 0) {
				int colon = body.indexOf(':', idx);
				int start = body.indexOf('"', colon + 1);
				int end = start >= 0 ? body.indexOf('"', start + 1) : -1;
				if (start >= 0 && end > start) {
					return body.substring(start + 1, end);
				}
			}
		}
		return body.length() > 200 ? body.substring(0, 200) : body;
	}

	private SysMqConfigDTO toDTO(SysMqConfig entity) {
		SysMqConfigDTO dto = new SysMqConfigDTO();
		BeanUtils.copyProperties(entity, dto);
		// 列表不回显密码
		dto.setPassword(null);
		return dto;
	}

}
