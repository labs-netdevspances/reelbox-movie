package com.reelbox.web;

import com.reelbox.config.RentalProperties;
import com.reelbox.domain.User;
import com.reelbox.service.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.LinkedHashMap;
import java.util.Map;

/** Values every page needs: the logged-in user, the rental settings and the current URL. */
@ControllerAdvice
public class GlobalModel {

    private final CurrentUser currentUser;
    private final RentalProperties props;

    public GlobalModel(CurrentUser currentUser, RentalProperties props) {
        this.currentUser = currentUser;
        this.props = props;
    }

    @ModelAttribute("currentUser")
    public User currentUser() {
        return currentUser.get().orElse(null);
    }

    @ModelAttribute("cfg")
    public RentalProperties cfg() {
        return props;
    }

    @ModelAttribute("path")
    public String path(HttpServletRequest req) {
        return req.getRequestURI().substring(req.getContextPath().length());
    }

    @ModelAttribute("query")
    public Map<String, String> query(HttpServletRequest req) {
        Map<String, String> q = new LinkedHashMap<>();
        req.getParameterMap().forEach((k, v) -> {
            if (v.length > 0 && !k.startsWith("_")) q.put(k, v[0]);
        });
        return q;
    }
}
