package com.saladay.admin;

import java.net.URI;
import java.security.Principal;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.saladay.common.web.ApiException;

/**
 * Common model attributes of the back office pages, and business errors shown as a flash
 * message on the page the form was sent from (Post/Redirect/Get).
 */
@ControllerAdvice(basePackages = "com.saladay.admin")
public class AdminWebAdvice {

    private static final Logger log = LoggerFactory.getLogger(AdminWebAdvice.class);

    @ModelAttribute("currentUser")
    String currentUser(Principal principal) {
        return principal == null ? null : principal.getName();
    }

    @ModelAttribute("isAdmin")
    boolean isAdmin(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    @ModelAttribute("currentPath")
    String currentPath(HttpServletRequest request) {
        return request.getRequestURI();
    }

    /** Path and query of this page, for "come back here" redirects. */
    @ModelAttribute("currentUrl")
    String currentUrl(HttpServletRequest request) {
        return request.getQueryString() == null ? request.getRequestURI()
                : request.getRequestURI() + "?" + request.getQueryString();
    }

    @ExceptionHandler(ApiException.class)
    String handleApi(ApiException ex, HttpServletRequest request, RedirectAttributes redirect) {
        log.info("Admin {} {} rejected: {} {}", request.getMethod(), request.getRequestURI(),
                ex.getErrorCode(), ex.getMessage());
        redirect.addFlashAttribute("error", ex.getMessage());
        return "redirect:" + backTo(request);
    }

    /** Same-site Referer path, otherwise the dashboard. Never redirects off the admin area. */
    static String backTo(HttpServletRequest request) {
        String referer = request.getHeader("Referer");
        if (referer != null) {
            try {
                URI uri = URI.create(referer);
                String path = uri.getRawPath();
                if (path != null && path.startsWith("/admin") && !path.startsWith("//")
                        && (uri.getHost() == null || uri.getHost().equals(request.getServerName()))) {
                    return uri.getRawQuery() == null ? path : path + "?" + uri.getRawQuery();
                }
            } catch (IllegalArgumentException ignored) {
                // fall through
            }
        }
        return "/admin";
    }
}
