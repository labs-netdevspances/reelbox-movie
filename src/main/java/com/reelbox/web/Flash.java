package com.reelbox.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.ui.Model;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.SessionFlashMapManager;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/** Toast messages that survive a redirect (or show on the page being rendered). */
public final class Flash {

    public static final String KEY = "toasts";

    private Flash() {}

    @SuppressWarnings("unchecked")
    public static void add(RedirectAttributes ra, String category, String message) {
        var list = (List<Toast>) ra.getFlashAttributes().get(KEY);
        if (list == null) {
            list = new ArrayList<>();
            ra.addFlashAttribute(KEY, list);
        }
        list.add(new Toast(category, message));
    }

    @SuppressWarnings("unchecked")
    public static void add(Model model, String category, String message) {
        var list = (List<Toast>) model.getAttribute(KEY);
        if (list == null) {
            list = new ArrayList<>();
            model.addAttribute(KEY, list);
        }
        list.add(new Toast(category, message));
    }

    /** For security filters, which run before Spring MVC sets up flash attributes. */
    public static void addFromFilter(HttpServletRequest req, HttpServletResponse res, String category, String message) {
        FlashMap map = new FlashMap();
        map.put(KEY, new ArrayList<>(List.of(new Toast(category, message))));
        new SessionFlashMapManager().saveOutputFlashMap(map, req, res);
    }

    /** Only relative paths on this site, so a crafted ?next= can't redirect elsewhere. */
    public static String safeNext(String target) {
        if (target == null || target.isBlank() || !target.startsWith("/") || target.startsWith("//")
                || target.startsWith("/\\")) {
            return null;
        }
        try {
            URI uri = URI.create(target);
            return uri.getScheme() == null && uri.getHost() == null ? target : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
