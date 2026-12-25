package com.cloudwaer.blog.serve.search;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cloudwaer.blog.serve.entity.BlogArticle;
import com.cloudwaer.blog.serve.entity.BlogCategory;
import com.cloudwaer.blog.serve.entity.BlogTag;
import com.cloudwaer.blog.serve.mapper.BlogArticleMapper;
import com.cloudwaer.blog.serve.mapper.BlogCategoryMapper;
import com.cloudwaer.blog.serve.mapper.BlogTagMapper;
import com.cloudwaer.search.api.dto.ModuleSearchRequestDTO;
import com.cloudwaer.search.api.dto.ModuleSearchResultDTO;
import com.cloudwaer.search.api.dto.SearchHitDTO;
import com.cloudwaer.search.api.spi.ModuleSearchProvider;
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
 * blog 模块全局检索（文章 / 标签 / 分类）。
 *
 * @author cloudwaer
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BlogModuleSearchProvider implements ModuleSearchProvider {

	public static final String MODULE = "blog";

	public static final String SOURCE_ARTICLE = "blog.article";

	public static final String SOURCE_TAG = "blog.tag";

	public static final String SOURCE_CATEGORY = "blog.category";

	/** 已发布 */
	private static final int PUBLISH_PUBLISHED = 1;

	private final BlogArticleMapper blogArticleMapper;

	private final BlogTagMapper blogTagMapper;

	private final BlogCategoryMapper blogCategoryMapper;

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
		boolean searchArticle = sourceKeys.isEmpty() || sourceKeys.contains(SOURCE_ARTICLE);
		boolean searchTag = sourceKeys.isEmpty() || sourceKeys.contains(SOURCE_TAG);
		boolean searchCategory = sourceKeys.isEmpty() || sourceKeys.contains(SOURCE_CATEGORY);
		if (!searchArticle && !searchTag && !searchCategory) {
			result.setTookMs(System.currentTimeMillis() - start);
			return result;
		}

		List<String> fieldKeys = request.getFieldKeys() == null || request.getFieldKeys().isEmpty()
				? List.of("title", "summary") : request.getFieldKeys();
		int limit = Math.max(1, request.getLimit());
		List<String> userPerms = request.getPermissions();
		boolean seeAllArticle = hasAny(userPerms, "blog:article:view", "blog:article", "blog:article:edit",
				"blog:article:add", "blog:article:delete");

		if (searchArticle) {
			result.getHits().addAll(searchArticles(keyword, fieldKeys, limit, seeAllArticle));
		}
		if (searchTag && result.getHits().size() < limit) {
			result.getHits().addAll(searchTags(keyword, limit - result.getHits().size()));
		}
		if (searchCategory && result.getHits().size() < limit) {
			result.getHits().addAll(searchCategories(keyword, limit - result.getHits().size()));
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

	private List<SearchHitDTO> searchArticles(String keyword, List<String> fieldKeys, int limit, boolean seeAll) {
		LambdaQueryWrapper<BlogArticle> wrapper = new LambdaQueryWrapper<>();
		wrapper.and(w -> {
			boolean first = true;
			for (String field : fieldKeys) {
				switch (field) {
					case "title" -> {
						if (!first) {
							w.or();
						}
						w.like(BlogArticle::getTitle, keyword);
						first = false;
					}
					case "summary" -> {
						if (!first) {
							w.or();
						}
						w.like(BlogArticle::getSummary, keyword);
						first = false;
					}
					case "content" -> {
						if (!first) {
							w.or();
						}
						w.like(BlogArticle::getContent, keyword);
						first = false;
					}
					default -> {
					}
				}
			}
			if (first) {
				w.like(BlogArticle::getTitle, keyword);
			}
		});
		// 无文章管理权限时仅已发布
		if (!seeAll) {
			wrapper.eq(BlogArticle::getPublishStatus, PUBLISH_PUBLISHED);
		}
		wrapper.orderByDesc(BlogArticle::getPublishTime).last("LIMIT " + limit);

		List<SearchHitDTO> hits = new ArrayList<>();
		for (BlogArticle article : blogArticleMapper.selectList(wrapper)) {
			SearchHitDTO hit = new SearchHitDTO();
			hit.setId(String.valueOf(article.getId()));
			hit.setSourceKey(SOURCE_ARTICLE);
			hit.setModule(MODULE);
			hit.setSourceType("detail");
			hit.setTitle(article.getTitle());
			hit.setSnippet(buildSnippet(article.getTitle(), article.getSummary(), article.getContent(), keyword));
			// 管理端文章页；带 keyword 便于落地后过滤
			hit.setRoute("/blog/articlemanagement?keyword=" + encode(keyword));
			hit.setScore(scoreOf(article.getTitle(), article.getSummary(), keyword, 0.75));
			Map<String, Object> extra = new LinkedHashMap<>();
			extra.put("publishStatus", article.getPublishStatus());
			extra.put("authorName", article.getAuthorName());
			hit.setExtra(extra);
			hits.add(hit);
		}
		return hits;
	}

	private List<SearchHitDTO> searchTags(String keyword, int limit) {
		if (limit <= 0) {
			return List.of();
		}
		LambdaQueryWrapper<BlogTag> wrapper = new LambdaQueryWrapper<>();
		wrapper.and(w -> w.like(BlogTag::getName, keyword).or().like(BlogTag::getSlug, keyword)).last("LIMIT " + limit);
		List<SearchHitDTO> hits = new ArrayList<>();
		for (BlogTag tag : blogTagMapper.selectList(wrapper)) {
			SearchHitDTO hit = new SearchHitDTO();
			hit.setId(String.valueOf(tag.getId()));
			hit.setSourceKey(SOURCE_TAG);
			hit.setModule(MODULE);
			hit.setSourceType("list");
			hit.setTitle(tag.getName());
			hit.setSnippet(StringUtils.hasText(tag.getSlug()) ? tag.getSlug() : "标签");
			hit.setRoute("/blog/tagmanagement");
			hit.setScore(scoreOf(tag.getName(), tag.getSlug(), keyword, 0.65));
			hits.add(hit);
		}
		return hits;
	}

	private List<SearchHitDTO> searchCategories(String keyword, int limit) {
		if (limit <= 0) {
			return List.of();
		}
		LambdaQueryWrapper<BlogCategory> wrapper = new LambdaQueryWrapper<>();
		wrapper.like(BlogCategory::getName, keyword).last("LIMIT " + limit);
		List<SearchHitDTO> hits = new ArrayList<>();
		for (BlogCategory category : blogCategoryMapper.selectList(wrapper)) {
			SearchHitDTO hit = new SearchHitDTO();
			hit.setId(String.valueOf(category.getId()));
			hit.setSourceKey(SOURCE_CATEGORY);
			hit.setModule(MODULE);
			hit.setSourceType("list");
			hit.setTitle(category.getName());
			hit.setSnippet(StringUtils.hasText(category.getDescription()) ? category.getDescription() : "分类");
			hit.setRoute("/blog/categorymanagement");
			hit.setScore(scoreOf(category.getName(), category.getDescription(), keyword, 0.6));
			hits.add(hit);
		}
		return hits;
	}

	/**
	 * 导出全量命中（ES 同步用）：不按发布状态过滤（extra 携带 publishStatus，查询侧再过滤）。
	 */
	@Override
	public List<SearchHitDTO> export(String sourceKey, int offset, int limit) {
		int pageSize = Math.max(1, Math.min(limit, 1000));
		int from = Math.max(0, offset);
		if (SOURCE_ARTICLE.equals(sourceKey)) {
			LambdaQueryWrapper<BlogArticle> wrapper = new LambdaQueryWrapper<>();
			wrapper.orderByAsc(BlogArticle::getId).last("LIMIT " + pageSize + " OFFSET " + from);
			List<SearchHitDTO> hits = new ArrayList<>();
			for (BlogArticle article : blogArticleMapper.selectList(wrapper)) {
				SearchHitDTO hit = new SearchHitDTO();
				hit.setId(String.valueOf(article.getId()));
				hit.setSourceKey(SOURCE_ARTICLE);
				hit.setModule(MODULE);
				hit.setSourceType("detail");
				hit.setTitle(article.getTitle());
				hit.setSnippet(StringUtils.hasText(article.getSummary()) ? article.getSummary() : article.getTitle());
				hit.setRoute("/blog/articlemanagement");
				hit.setScore(0.5);
				Map<String, Object> extra = new LinkedHashMap<>();
				extra.put("publishStatus", article.getPublishStatus());
				extra.put("authorName", article.getAuthorName());
				hit.setExtra(extra);
				String body = article.getContent() == null ? "" : article.getContent();
				hit.setContent(article.getTitle() + " " + (article.getSummary() == null ? "" : article.getSummary())
						+ " " + (body.length() > 5000 ? body.substring(0, 5000) : body));
				hits.add(hit);
			}
			return hits;
		}
		if (SOURCE_TAG.equals(sourceKey)) {
			LambdaQueryWrapper<BlogTag> wrapper = new LambdaQueryWrapper<>();
			wrapper.orderByAsc(BlogTag::getId).last("LIMIT " + pageSize + " OFFSET " + from);
			List<SearchHitDTO> hits = new ArrayList<>();
			for (BlogTag tag : blogTagMapper.selectList(wrapper)) {
				SearchHitDTO hit = new SearchHitDTO();
				hit.setId(String.valueOf(tag.getId()));
				hit.setSourceKey(SOURCE_TAG);
				hit.setModule(MODULE);
				hit.setSourceType("list");
				hit.setTitle(tag.getName());
				hit.setSnippet(StringUtils.hasText(tag.getSlug()) ? tag.getSlug() : "标签");
				hit.setRoute("/blog/tagmanagement");
				hit.setScore(0.5);
				hit.setContent(tag.getName() + " " + (tag.getSlug() == null ? "" : tag.getSlug()));
				hits.add(hit);
			}
			return hits;
		}
		if (SOURCE_CATEGORY.equals(sourceKey)) {
			LambdaQueryWrapper<BlogCategory> wrapper = new LambdaQueryWrapper<>();
			wrapper.orderByAsc(BlogCategory::getId).last("LIMIT " + pageSize + " OFFSET " + from);
			List<SearchHitDTO> hits = new ArrayList<>();
			for (BlogCategory category : blogCategoryMapper.selectList(wrapper)) {
				SearchHitDTO hit = new SearchHitDTO();
				hit.setId(String.valueOf(category.getId()));
				hit.setSourceKey(SOURCE_CATEGORY);
				hit.setModule(MODULE);
				hit.setSourceType("list");
				hit.setTitle(category.getName());
				hit.setSnippet(StringUtils.hasText(category.getDescription()) ? category.getDescription() : "分类");
				hit.setRoute("/blog/categorymanagement");
				hit.setScore(0.5);
				hit.setContent(category.getName() + " "
						+ (category.getDescription() == null ? "" : category.getDescription()));
				hits.add(hit);
			}
			return hits;
		}
		return List.of();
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

	private String encode(String value) {
		return java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8).replace("+", "%20");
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
