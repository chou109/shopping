package com.neuedu.system.domain;

import lombok.Getter;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Locale;

/** Search constraints shared by the storefront and the assistant. */
@Getter
public class PublicProductQuery {
    private static final BigDecimal MAX_CATALOG_PRICE = new BigDecimal("99999999.99");

    private final String keyword;
    private final String keywordPattern;
    private final Long categoryId;
    private final String categoryName;
    private final BigDecimal maxPrice;
    private final String sort;

    public PublicProductQuery(String keyword, Long categoryId, String categoryName, BigDecimal maxPrice) {
        this(keyword, categoryId, categoryName, maxPrice, null);
    }

    public PublicProductQuery(String keyword, Long categoryId, String categoryName, BigDecimal maxPrice, String sort) {
        this.sort = trimmed(sort);
        String term = trimmed(keyword);
        this.categoryId = categoryId;
        this.categoryName = categoryLabel(trimmed(categoryName));
        this.keyword = this.categoryName != null && this.categoryName.equals(categoryLabel(term)) ? null : term;
        this.maxPrice = maxPrice;
        keywordPattern = this.keyword == null ? null : "%" + this.keyword.toLowerCase(Locale.ROOT)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    public String getInferredCategory() {
        return categoryId == null && categoryName == null ? categoryLabel(keyword) : null;
    }

    public boolean isValid() {
        return (keyword == null || keyword.length() <= 80)
                && (categoryId == null || categoryId > 0)
                && (sort == null || "price-asc".equals(sort) || "price-desc".equals(sort))
                && (categoryName == null || categoryName.length() <= 80)
                && (maxPrice == null || (maxPrice.signum() >= 0 && maxPrice.scale() <= 2
                    && maxPrice.compareTo(MAX_CATALOG_PRICE) <= 0));
    }

    private static String categoryLabel(String value) {
        if (Arrays.asList("手机", "智能手机", "手机整机").contains(value)) return "手机通讯";
        return value;
    }

    private static String trimmed(String value) {
        if (value == null || value.trim().isEmpty()) return null;
        return value.trim();
    }
}
