package com.smartenvelope.config;

import com.smartenvelope.repository.UserRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import com.smartenvelope.service.LoginAttemptService;

import java.io.IOException;

/** Sends users to notification email verification after login until a destination is verified. */
@Component
public class NotificationEmailSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private final UserRepository userRepository;
    private final LoginAttemptService loginAttempts;

    public NotificationEmailSuccessHandler(UserRepository userRepository, LoginAttemptService loginAttempts) {
        this.userRepository = userRepository;
        this.loginAttempts = loginAttempts;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication) throws IOException, ServletException {
        // Chạy sau khi SecurityConfig xác thực thành công; authentication.getName() là username của principal.
        boolean verified = userRepository.findByUsername(authentication.getName())
                .or(() -> userRepository.findByEmail(authentication.getName()))
                .map(user -> user.isNotificationEmailVerified()
                        && user.getNotificationEmail() != null && !user.getNotificationEmail().isBlank())
                .orElse(false);
        loginAttempts.succeeded(request.getRemoteAddr());
        clearAuthenticationAttributes(request);
        // Người chưa có email nhận thông báo đã xác minh sẽ được dẫn đến phần thiết lập email.
        getRedirectStrategy().sendRedirect(request, response,
                verified ? "/dashboard" : "/alerts?setupEmail=true#notification-email");
    }
}
