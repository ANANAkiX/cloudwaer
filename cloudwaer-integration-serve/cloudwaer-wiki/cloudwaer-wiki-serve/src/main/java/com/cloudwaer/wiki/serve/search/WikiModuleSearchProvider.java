package com.cloudwaer.wiki.serve.search;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cloudwaer.common.core.util.SecurityContextUtil;
import com.cloudwaer.search.api.dto.ModuleSearchRequestDTO;
import com.cloudwaer.search.api.dto.ModuleSearchResultDTO;
import com.cloudwaer.search.api.dto.SearchHitDTO;
import com.cloudwaer.search.api.spi.ModuleSearchProvider;
import com.cloudwaer.wiki.serve.entity.WikiDoc;
import com.cloudwaer.wiki.serve.entity.WikiSpace;
import com.cloudwaer.wiki.serve.mapper.WikiDocMapper;
import com.cloudwaer.wiki.serve.mapper.WikiSpaceMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * wiki 模块全局检索（文档 / 空间）。
 *
 * @author cloudwaer
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WikiModuleSearchProvider implements ModuleSearchProvider {

	public static final String MODULE = "wiki";

	public static final String SOURCE_DOC = "wiki.doc";

	public static final String SOURCE_SPACE = "wiki.space";

	private final WikiDocMapper wikiDocMapper;

	private final WikiSpaceMapper wikiSpaceMapper;

	@Override
	public String getModule() {
		return MODULE;
	}

	@Override
	public ModuleSearchResultDTO search(ModuleSearchRequestDTO request) {
		long start = System.currentTimeMillis();
		ModuleSearchResultDTO result = new ModuleSearchResultDTO();
		result.setModule(MODULE);
		result.setHits(new ArrayList<>());

		String keyword = request.getKeyword() == null ? "" : request.getKeyword().trim();
		if (!StringUtils.hasText(keyword)) {
			result.setTookMs(System.currentTimeMillis() - start);
			return result;
		}
		Set<String> sourceKeys = request.getSourceKeys() == null ? Set.of()
				: request.getSourceKeys().stream().collect(Collectors.toSet());
		boolean searchDoc = sourceKeys.isEmpty() || sourceKeys.contains(SOURCE_DOC);
		boolean searchSpace = sourceKeys.isEmpty() || sourceKeys.contains(SOURCE_SPACE);
		if (!searchDoc && !searchSpace) {
			result.setTookMs(System.currentTimeMillis() - start);
			return result;
		}

		List<String> fieldKeys = request.getFieldKeys() == null || request.getFieldKeys().isEmpty()
				? List.of("title", "summary") : request.getFieldKeys();
		int limit = Math.max(1, request.getLimit());
		List<String> userPerms = request.getPermissions();
		boolean canSeeAllDoc = hasAny(userPerms, "wiki:doc:view", "wiki:doc", "wiki:doc:edit", "wiki:doc:add");
		boolean canSeeAllSpace = hasAny(userPerms, "wiki:space:view", "wiki:space");

		if (searchDoc) {
			result.getHits().addAll(searchDocs(keyword, fieldKeys, limit, canSeeAllDoc));
		}
		if (searchSpace && result.getHits().size() < limit) {
			result.getHits().addAll(searchSpaces(keyword, fieldKeys, limit - result.getHits().size(), canSeeAllSpace));
		}

		result.getHits()
			.sort((a, b) -> Double.compare(b.getScore() == null ? 0 : b.getScore(),
					a.getScore() == null ? 0 : a.getScore()));
		if (result.getHits().size() > limit) {
			result.setHits(new ArrayList<>(result.getHits().subList(0, limit)));
		}
		result.setTookMs(System.currentTimeMillis() - start);
		return result;
	}

	private List<SearchHitDTO> searchDocs(String keyword, List<String> fieldKeys, int limit, boolean seeAll) {
		LambdaQueryWrapper<WikiDoc> wrapper = new LambdaQueryWrapper<>();
		wrapper.and(w -> {
			boolean first = true;
			for (String field : fieldKeys) {
				switch (field) {
					case "title" -> {
						if (!first) {
							w.or();
						}
						w.like(WikiDoc::getTitle, keyword);
						first = false;
					}
					case "summary" -> {
						if (!first) {
							w.or();
						}
						w.like(WikiDoc::getSummary, keyword);
						first = false;
					}
					case "content" -> {
						if (!first) {
							w.or();
						}
						w.like(WikiDoc::getContent, keyword);
						first = false;
					}
					default -> {
					}
				}
			}
			if (first) {
				w.like(WikiDoc::getTitle, keyword);
			}
		});
		// 无文档管理权限时仅公开文档
		if (!seeAll) {
			wrapper.eq(WikiDoc::getPublicRead, 1);
		}
		wrapper.orderByDesc(WikiDoc::getUpdateTime).last("LIMIT " + limit);

		List<WikiDoc> docs = wikiDocMapper.selectList(wrapper);
		List<SearchHitDTO> hits = new ArrayList<>();
		Long userId = requestUserId();
		for (WikiDoc doc : docs) {
			if (!seeAll && doc.getPublicRead() == null && userId != null && !userId.equals(doc.getAuthorId())) {
				continue;
			}
			SearchHitDTO hit = new SearchHitDTO();
			hit.setId(String.valueOf(doc.getId()));
			hit.setSourceKey(SOURCE_DOC);
			hit.setModule(MODULE);
			hit.setSourceType("detail");
			hit.setTitle(doc.getTitle());
			hit.setSnippet(buildSnippet(doc.getTitle(), doc.getSummary(), doc.getContent(), keyword));
			hit.setRoute("/wiki/docmanagement?spaceId=" + doc.getSpaceId() + "&docId=" + doc.getId());
			hit.setScore(scoreOf(doc.getTitle(), doc.getSummary(), keyword, 0.7));
			Map<String, Object> extra = new LinkedHashMap<>();
			extra.put("spaceId", doc.getSpaceId());
			extra.put("authorName", doc.getAuthorName());
			hit.setExtra(extra);
			hits.add(hit);
		}
		return hits;
	}

	private List<SearchHitDTO> searchSpaces(String keyword, List<String> fieldKeys, int limit, boolean seeAll) {
		if (limit <= 0) {
			return List.of();
		}
		LambdaQueryWrapper<WikiSpace> wrapper = new LambdaQueryWrapper<>();
		wrapper.and(w -> {
			boolean first = true;
			for (String field : fieldKeys) {
				if ("name".equals(field) || "title".equals(field)) {
					if (!first) {
						w.or();
					}
					w.like(WikiSpace::getName, keyword);
					first = false;
				}
				else if ("description".equals(field)) {
					if (!first) {
						w.or();
					}
					w.like(WikiSpace::getDescription, keyword);
					first = false;
				}
			}
			if (first) {
				w.like(WikiSpace::getName, keyword);
			}
		});
		if (!seeAll) {
			wrapper.eq(WikiSpace::getPublicRead, 1);
		}
		wrapper.last("LIMIT " + limit);

		List<SearchHitDTO> hits = new ArrayList<>();
		for (WikiSpace space : wikiSpaceMapper.selectList(wrapper)) {
			SearchHitDTO hit = new SearchHitDTO();
			hit.setId(String.valueOf(space.getId()));
			hit.setSourceKey(SOURCE_SPACE);
			hit.setModule(MODULE);
			hit.setSourceType("list");
			hit.setTitle(space.getName());
			hit.setSnippet(StringUtils.hasText(space.getDescription()) ? space.getDescription() : space.getSlug());
			hit.setRoute("/wiki/spacemanagement");
			hit.setScore(scoreOf(space.getName(), space.getDescription(), keyword, 0.65));
			hits.add(hit);
		}
		return hits;
	}

	/**
	 * 导出全量命中（ES 同步用）：不按可见性过滤（extra 携带 publicRead/authorId，查询侧再过滤）。
	 */
	@Override
	public List<SearchHitDTO> export(String sourceKey, int offset, int limit) {
		int pageSize = Math.max(1, Math.min(limit, 1000));
		int from = Math.max(0, offset);
		if (SOURCE_DOC.equals(sourceKey)) {
			LambdaQueryWrapper<WikiDoc> wrapper = new LambdaQueryWrapper<>();
			wrapper.orderByAsc(WikiDoc::getId).last("LIMIT " + pageSize + " OFFSET " + from);
			List<SearchHitDTO> hits = new ArrayList<>();
			for (WikiDoc doc : wikiDocMapper.selectList(wrapper)) {
				SearchHitDTO hit = new SearchHitDTO();
				hit.setId(String.valueOf(doc.getId()));
				hit.setSourceKey(SOURCE_DOC);
				hit.setModule(MODULE);
				hit.setSourceType("detail");
				hit.setTitle(doc.getTitle());
				hit.setSnippet(StringUtils.hasText(doc.getSummary()) ? doc.getSummary() : doc.getTitle());
				hit.setRoute("/wiki/docmanagement?spaceId=" + doc.getSpaceId() + "&docId=" + doc.getId());
				hit.setScore(0.5);
				Map<String, Object> extra = new LinkedHashMap<>();
				extra.put("spaceId", doc.getSpaceId());
				extra.put("authorId", doc.getAuthorId());
				extra.put("authorName", doc.getAuthorName());
				extra.put("publicRead", doc.getPublicRead());
				hit.setExtra(extra);
				String body = doc.getContent() == null ? "" : doc.getContent();
				hit.setContent(doc.getTitle() + " " + (doc.getSummary() == null ? "" : doc.getSummary()) + " "
						+ (body.length() > 5000 ? body.substring(0, 5000) : body));
				hits.add(hit);
			}
			return hits;
		}
		if (SOURCE_SPACE.equals(sourceKey)) {
			LambdaQueryWrapper<WikiSpace> wrapper = new LambdaQueryWrapper<>();
			wrapper.orderByAsc(WikiSpace::getId).last("LIMIT " + pageSize + " OFFSET " + from);
			List<SearchHitDTO> hits = new ArrayList<>();
			for (WikiSpace space : wikiSpaceMapper.selectList(wrapper)) {
				SearchHitDTO hit = new SearchHitDTO();
				hit.setId(String.valueOf(space.getId()));
				hit.setSourceKey(SOURCE_SPACE);
				hit.setModule(MODULE);
				hit.setSourceType("list");
				hit.setTitle(space.getName());
				hit.setSnippet(StringUtils.hasText(space.getDescription()) ? space.getDescription() : space.getSlug());
				hit.setRoute("/wiki/spacemanagement");
				hit.setScore(0.5);
				Map<String, Object> extra = new LinkedHashMap<>();
				extra.put("publicRead", space.getPublicRead());
				hit.setExtra(extra);
				hit.setContent(space.getName() + " " + (space.getDescription() == null ? "" : space.getDescription()));
				hits.add(hit);
			}
			return hits;
		}
		return List.of();
	}

	private Long requestUserId() {
		try {
			return SecurityContextUtil.getCurrentUserId();
		}
		catch (Exception e) {
			return null;
		}
	}

	private boolean hasAny(List<String> perms, String... codes) {
		if (perms == null || perms.isEmpty()) {
			return false;
		}
		for (String code : codes) {
			if (perms.contains(code)) {
				return true;
			}
		}
		return false;
	}

	private String buildSnippet(String title, String summary, String content, String keyword) {
		String source = StringUtils.hasText(summary) ? summary : content;
		if (!StringUtils.hasText(source)) {
			return title;
		}
		String plain = source.replaceAll("[#*`>\\[\\]()!]", " ").replaceAll("\\s+", " ").trim();
		int idx = plain.toLowerCase().indexOf(keyword.toLowerCase());
		if (idx < 0) {
			return plain.length() > 100 ? plain.substring(0, 100) + "…" : plain;
		}
		int start = Math.max(0, idx - 30);
		int end = Math.min(plain.length(), idx + keyword.length() + 70);
		String piece = plain.substring(start, end);
		return (start > 0 ? "…" : "") + piece + (end < plain.length() ? "…" : "");
	}

	private double scoreOf(String title, String body, String keyword, double base) {
		String kw = keyword.toLowerCase();
		if (title != null && title.toLowerCase().contains(kw)) {
			return Math.min(1.0, base + 0.2);
		}
		if (body != null && body.toLowerCase().contains(kw)) {
			return base;
		}
		return base - 0.15;
	}

}
