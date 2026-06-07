package com.evoting.evoting_backend.config;

import com.evoting.evoting_backend.service.RateLimitService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    @Autowired
    private RateLimitService rateLimitService;

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) throws Exception {

        String endpoint = request.getRequestURI();
        String clientIp = getClientIpAddress(request);

        // ✅ ALWAYS ALLOW CRYPTOGRAPHIC FLOWS
        if (endpoint.startsWith("/api/registration")
                || endpoint.startsWith("/api/threshold")
                || endpoint.startsWith("/api/zkp")
                || endpoint.startsWith("/actuator")) {
            return true;
        }

        // IP-based rate limiting
        if (!rateLimitService.isIpAllowed(clientIp, endpoint)) {
            sendRateLimitError(response, "IP rate limit exceeded");
            return false;
        }

        // User-based rate limiting
        if (isAuthenticated()) {
            String username = getCurrentUsername();
            if (!rateLimitService.isUserAllowed(username, endpoint)) {
                sendRateLimitError(response, "User rate limit exceeded");
                return false;
            }
        }

        return true;
    }

    private void sendRateLimitError(HttpServletResponse response, String message) throws Exception {
        response.setStatus(429);
        response.setContentType("application/json");
        response.getWriter().write(
                "{\"success\":false,\"message\":\"" + message + "\"}"
        );
    }

    private String getClientIpAddress(HttpServletRequest request) {
        String xf = request.getHeader("X-Forwarded-For");
        if (xf != null && !xf.isEmpty()) {
            return xf.split(",")[0];
        }
        return request.getRemoteAddr();
    }

    private boolean isAuthenticated() {
        return SecurityContextHolder.getContext().getAuthentication() != null &&
                SecurityContextHolder.getContext().getAuthentication().isAuthenticated() &&
                !"anonymousUser".equals(
                        SecurityContextHolder.getContext().getAuthentication().getPrincipal());
    }

    private String getCurrentUsername() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if (principal instanceof UserDetails userDetails) {
            return userDetails.getUsername();
        }
        return principal.toString();
    }
}
