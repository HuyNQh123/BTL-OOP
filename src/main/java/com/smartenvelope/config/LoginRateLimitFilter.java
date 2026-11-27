package com.smartenvelope.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

/** Per-process throttle for repeated form-login attempts. */
public class LoginRateLimitFilter extends OncePerRequestFilter {
    private final com.smartenvelope.service.LoginAttemptService attempts;

    public LoginRateLimitFilter(com.smartenvelope.service.LoginAttemptService attempts) { this.attempts = attempts; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if ("POST".equalsIgnoreCase(request.getMethod()) && "/login".equals(request.getServletPath())) {
            String ip = request.getRemoteAddr();
            if (attempts.isBlocked(ip)) {
                response.setStatus(429);
                response.setHeader("Retry-After", "60");
                response.setContentType("text/plain;charset=UTF-8");
                response.getWriter().write("Bạn đã thử đăng nhập quá nhiều lần. Hãy đợi một phút rồi thử lại.");
                return;
            }
        }
        chain.doFilter(request, response);
    }

}
