package com.reelbox.service;

import java.util.LinkedHashMap;
import java.util.Map;

/** Search, filter and sort options of the catalog page (all optional). */
public record CatalogFilter(String q, Long genre, Integer year, String mpaa, Double minScore,
                            boolean available, String sort) {

    public static final Map<String, String> SORTS = new LinkedHashMap<>();
    static {
        SORTS.put("title", "Title (A–Z)");
        SORTS.put("newest", "Newest releases");
        SORTS.put("popular", "Most rented");
        SORTS.put("rating", "Top rated by customers");
        SORTS.put("score", "Highest IMDb rating");
        SORTS.put("price_asc", "Price: low to high");
        SORTS.put("price_desc", "Price: high to low");
    }

    public CatalogFilter {
        q = q == null ? "" : q.strip();
        if (sort == null || !SORTS.containsKey(sort)) sort = "title";
    }
}
