package com.reelbox.web;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** URL building for filter chips and pagination, used by templates as {@code @url}. */
@Component("url")
public class UrlHelper {

    /**
     * The current URL with some query parameters changed: pass name/value pairs; a null or empty value removes
     * the parameter. The page number is reset unless it's one of the changes.
     */
    public String with(String path, Map<String, String> query, Object... changes) {
        Map<String, String> params = new LinkedHashMap<>(query == null ? Map.of() : query);
        params.remove("page");
        for (int i = 0; i + 1 < changes.length; i += 2) {
            String key = String.valueOf(changes[i]);
            Object value = changes[i + 1];
            if (value == null || value.toString().isEmpty()) params.remove(key);
            else params.put(key, value.toString());
        }
        StringBuilder sb = new StringBuilder(path == null ? "" : path);
        String sep = "?";
        for (var e : params.entrySet()) {
            if (e.getValue() == null || e.getValue().isEmpty()) continue;
            sb.append(sep).append(enc(e.getKey())).append('=').append(enc(e.getValue()));
            sep = "&";
        }
        return sb.toString();
    }

    /** 1-based page numbers to show, with null for a "…" gap (first, last and two either side of the current). */
    public List<Integer> pages(Page<?> page) {
        int total = page.getTotalPages(), current = page.getNumber() + 1;
        List<Integer> out = new ArrayList<>();
        Integer last = null;
        for (int n = 1; n <= total; n++) {
            if (n == 1 || n == total || Math.abs(n - current) <= 2) {
                if (last != null && n - last > 1) out.add(null);
                out.add(n);
                last = n;
            }
        }
        return out;
    }

    /** "active" when the current path starts with one of the prefixes ("/" matches only the home page). */
    public String active(String path, String... prefixes) {
        if (path == null) return "";
        for (String p : prefixes) {
            if (p.equals("/") ? path.equals("/") : path.startsWith(p)) return "active";
        }
        return "";
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
