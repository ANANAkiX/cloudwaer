package com.cloudwaer.search.serve.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cloudwaer.common.core.util.RedisUtil;
import com.cloudwaer.search.api.dto.SearchFieldDTO;
import com.cloudwaer.search.api.dto.SearchModuleOptionDTO;
import com.cloudwaer.search.api.dto.SearchSourceDTO;
import com.cloudwaer.search.api.dto.SearchSourceSaveDTO;
import com.cloudwaer.search.serve.entity.SearchField;
import com.cloudwaer.search.serve.entity.SearchSource;
import com.cloudwaer.search.serve.mapper.SearchFieldMapper;
import com.cloudwaer.search.serve.mapper.SearchSourceMapper;
import com.cloudwaer.search.serve.service.SearchSourceService;
import com.fasterxml.jackson.core.type.TypeReference;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 检索配置服务实现。
 *
 * @author cloudwaer
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchSourceServiceImpl implements SearchSourceService {

	private static final String CACHE_KEY = "cloudwaer:search:source:all";

	private final SearchSourceMapper searchSourceMapper;

	private final SearchFieldMapper searchFieldMapper;

	private final RedisUtil redisUtil;

	@Override
	public List<SearchSourceDTO> listAll() {
		return loadWithFields(null);
	}

	@Override
	public List<SearchSourceDTO> listByModule(String module) {
		return loadWithFields(module);
	}

	@Transactional(rollbackFor = Exception.class)
	@Override
	public Boolean save(SearchSourceSaveDTO dto) {
		if (dto == null || dto.getSource() == null || !StringUtils.hasText(dto.getSource().getSourceKey())) {
			throw new IllegalArgumentException("sourceKey 不能为空");
		}
		SearchSourceDTO src = dto.getSource();
		SearchSource entity = searchSourceMapper
			.selectOne(new LambdaQueryWrapper<SearchSource>().eq(SearchSource::getSourceKey, src.getSourceKey())
				.last("LIMIT 1"));
		if (entity == null) {
			entity = new SearchSource();
			entity.setSourceKey(src.getSourceKey());
		}
		entity.setModule(src.getModule());
		entity.setSourceType(src.getSourceType());
		entity.setTitle(src.getTitle());
		entity.setDescription(src.getDescription());
		entity.setRoutePath(src.getRoutePath());
		entity.setIcon(src.getIcon());
		entity.setWeight(src.getWeight() == null ? 100 : src.getWeight());
		entity.setEnabled(src.getEnabled() == null ? 1 : src.getEnabled());
		entity.setEngine(StringUtils.hasText(src.getEngine()) ? src.getEngine() : "like");
		entity.setIndexName(src.getIndexName());
		entity.setPermissionCode(src.getPermissionCode());
		if (entity.getId() == null) {
			searchSourceMapper.insert(entity);
		}
		else {
			searchSourceMapper.updateById(entity);
		}

		// 字段全量替换（逻辑删旧 + 插新）
		List<SearchField> oldFields = searchFieldMapper
			.selectList(new LambdaQueryWrapper<SearchField>().eq(SearchField::getSourceKey, src.getSourceKey()));
		if (!oldFields.isEmpty()) {
			searchFieldMapper.deleteBatchIds(oldFields.stream().map(SearchField::getId).collect(Collectors.toList()));
		}
		if (dto.getFields() != null) {
			int sort = 0;
			for (SearchFieldDTO f : dto.getFields()) {
				if (f == null || !StringUtils.hasText(f.getFieldKey())) {
					continue;
				}
				SearchField field = new SearchField();
				field.setSourceKey(src.getSourceKey());
				field.setFieldKey(f.getFieldKey());
				field.setColumnName(f.getColumnName());
				field.setLabel(StringUtils.hasText(f.getLabel()) ? f.getLabel() : f.getFieldKey());
				field.setMatchMode(StringUtils.hasText(f.getMatchMode()) ? f.getMatchMode() : "contains");
				field.setBoost(f.getBoost() == null ? 10 : f.getBoost());
				field.setEnabled(f.getEnabled() == null ? 1 : f.getEnabled());
				field.setSort(f.getSort() == null ? sort : f.getSort());
				sort++;
				searchFieldMapper.insert(field);
			}
		}
		evictCache();
		return Boolean.TRUE;
	}

	@Override
	public Boolean toggle(String sourceKey, Integer enabled) {
		SearchSource entity = searchSourceMapper.selectOne(
				new LambdaQueryWrapper<SearchSource>().eq(SearchSource::getSourceKey, sourceKey).last("LIMIT 1"));
		if (entity == null) {
			return Boolean.FALSE;
		}
		entity.setEnabled(enabled != null && enabled == 1 ? 1 : 0);
		searchSourceMapper.updateById(entity);
		evictCache();
		return Boolean.TRUE;
	}

	@Override
	public List<SearchSourceDTO> listEnabled() {
		List<SearchSourceDTO> cached = readCache();
		if (cached != null) {
			return cached.stream()
				.filter(s -> s.getEnabled() != null && s.getEnabled() == 1)
				.collect(Collectors.toList());
		}
		return loadWithFields(null).stream()
			.filter(s -> s.getEnabled() != null && s.getEnabled() == 1)
			.collect(Collectors.toList());
	}

	@Override
	public List<SearchModuleOptionDTO> listEnabledModules() {
		Map<String, SearchModuleOptionDTO> byModule = new LinkedHashMap<>();
		for (SearchSourceDTO s : listEnabled()) {
			String module = s.getModule();
			if (!StringUtils.hasText(module)) {
				continue;
			}
			SearchModuleOptionDTO opt = byModule.computeIfAbsent(module, m -> {
				SearchModuleOptionDTO o = new SearchModuleOptionDTO();
				o.setModule(m);
				o.setTitle(moduleDisplay(m));
				o.setIcon(moduleIcon(m));
				o.setSourceCount(0);
				return o;
			});
			opt.setSourceCount(opt.getSourceCount() + 1);
		}
		return new ArrayList<>(byModule.values());
	}

	private String moduleDisplay(String module) {
		return switch (module) {
			case "admin" -> "后台管理";
			case "wiki" -> "知识库";
			case "blog" -> "博客";
			case "flowable", "workflow" -> "工作流";
			case "codegen" -> "代码生成";
			default -> module;
		};
	}

	private String moduleIcon(String module) {
		return switch (module) {
			case "admin" -> "Setting";
			case "wiki" -> "Document";
			case "blog" -> "Notebook";
			case "flowable", "workflow" -> "Operation";
			case "codegen" -> "Files";
			default -> "Menu";
		};
	}

	private List<SearchSourceDTO> loadWithFields(String module) {
		LambdaQueryWrapper<SearchSource> wrapper = new LambdaQueryWrapper<>();
		if (StringUtils.hasText(module)) {
			wrapper.eq(SearchSource::getModule, module);
		}
		wrapper.orderByAsc(SearchSource::getModule).orderByDesc(SearchSource::getWeight);
		List<SearchSource> sources = searchSourceMapper.selectList(wrapper);
		if (sources.isEmpty()) {
			return new ArrayList<>();
		}
		List<String> keys = sources.stream().map(SearchSource::getSourceKey).collect(Collectors.toList());
		List<SearchField> fields = searchFieldMapper
			.selectList(new LambdaQueryWrapper<SearchField>().in(SearchField::getSourceKey, keys)
				.orderByAsc(SearchField::getSort));
		Map<String, List<SearchFieldDTO>> fieldMap = fields.stream()
			.map(this::toFieldDto)
			.collect(Collectors.groupingBy(SearchFieldDTO::getSourceKey));

		List<SearchSourceDTO> result = sources.stream().map(s -> {
			SearchSourceDTO dto = toSourceDto(s);
			dto.setFields(fieldMap.getOrDefault(s.getSourceKey(), new ArrayList<>()));
			return dto;
		}).collect(Collectors.toList());
		writeCache(result);
		return result;
	}

	private SearchSourceDTO toSourceDto(SearchSource s) {
		SearchSourceDTO dto = new SearchSourceDTO();
		dto.setId(s.getId() == null ? null : String.valueOf(s.getId()));
		dto.setSourceKey(s.getSourceKey());
		dto.setModule(s.getModule());
		dto.setSourceType(s.getSourceType());
		dto.setTitle(s.getTitle());
		dto.setDescription(s.getDescription());
		dto.setRoutePath(s.getRoutePath());
		dto.setIcon(s.getIcon());
		dto.setWeight(s.getWeight());
		dto.setEnabled(s.getEnabled());
		dto.setEngine(s.getEngine());
		dto.setIndexName(s.getIndexName());
		dto.setPermissionCode(s.getPermissionCode());
		return dto;
	}

	private SearchFieldDTO toFieldDto(SearchField f) {
		SearchFieldDTO dto = new SearchFieldDTO();
		dto.setId(f.getId() == null ? null : String.valueOf(f.getId()));
		dto.setSourceKey(f.getSourceKey());
		dto.setFieldKey(f.getFieldKey());
		dto.setColumnName(f.getColumnName());
		dto.setLabel(f.getLabel());
		dto.setMatchMode(f.getMatchMode());
		dto.setBoost(f.getBoost());
		dto.setEnabled(f.getEnabled());
		dto.setSort(f.getSort());
		return dto;
	}

	@SuppressWarnings("unchecked")
	private List<SearchSourceDTO> readCache() {
		try {
			Object raw = redisUtil.getObject(CACHE_KEY, new TypeReference<List<SearchSourceDTO>>() {
			});
			if (raw instanceof List<?> list && !list.isEmpty()) {
				return (List<SearchSourceDTO>) raw;
			}
		}
		catch (Exception e) {
			log.debug("search source cache read skip: {}", e.getMessage());
		}
		return null;
	}

	private void writeCache(List<SearchSourceDTO> data) {
		try {
			redisUtil.setObject(CACHE_KEY, data, 300);
		}
		catch (Exception e) {
			log.debug("search source cache write skip: {}", e.getMessage());
		}
	}

	private void evictCache() {
		try {
			redisUtil.delete(CACHE_KEY);
		}
		catch (Exception e) {
			log.debug("search source cache del skip: {}", e.getMessage());
		}
	}

}
