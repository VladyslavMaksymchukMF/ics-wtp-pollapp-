package com.example.pollapp.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.support.RequestContextUtils;

/**
 * Exposes a few request-scoped values to every Thymeleaf view (in the web package): the application
 * time zone (due dates are stored as UTC and displayed in {@code app.time-zone}), plus the current
 * request path and language so the header's language switch can link back to the same page.
 */
@ControllerAdvice(basePackages = "com.example.pollapp.web")
public class WebModelAdvice {

    @Value("${app.time-zone:UTC}")
    private String appTimeZone = "UTC";

    @ModelAttribute("appZone")
    public String appZone() {
        return appTimeZone;
    }

    /** Current request path (no query string), used to build language-switch links. */
    @ModelAttribute("currentPath")
    public String currentPath(HttpServletRequest request) {
        return request.getRequestURI();
    }

    /** Active language code (e.g. "en" / "uk") so the switch can mark the current one. */
    @ModelAttribute("currentLang")
    public String currentLang(HttpServletRequest request) {
        return RequestContextUtils.getLocale(request).getLanguage();
    }
}
