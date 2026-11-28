package com.smartenvelope.config;

import com.smartenvelope.service.CustomUserDetailsService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import com.smartenvelope.service.LoginAttemptService;

/**
 * Cấu hình bảo mật Spring Security cho hệ thống SmartEnvelope.
 * Quản lý xác thực người dùng, bảo vệ CSRF, phân quyền theo vai trò (USER, ADMIN)
 * và điều hướng luồng Đăng nhập - Đăng ký - Đăng xuất.
 * Phụ trách bởi: Thành viên 1.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final CustomUserDetailsService userDetailsService;
    private final NotificationEmailSuccessHandler notificationEmailSuccessHandler;

    public SecurityConfig(CustomUserDetailsService userDetailsService,
                          NotificationEmailSuccessHandler notificationEmailSuccessHandler) {
        this.userDetailsService = userDetailsService;
        this.notificationEmailSuccessHandler = notificationEmailSuccessHandler;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        // UserService dùng bean này để mã hóa lúc đăng ký; provider dùng lại để so lúc đăng nhập.
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        // POST /login được Spring Security xử lý và gọi CustomUserDetailsService, không qua AuthController.
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());
        return authProvider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) throws Exception {
        return authConfig.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, LoginAttemptService loginAttempts) throws Exception {
        http
            .authenticationProvider(authenticationProvider())
            .addFilterBefore(new LoginRateLimitFilter(loginAttempts), UsernamePasswordAuthenticationFilter.class)
            // 1. Phân quyền truy cập các đường dẫn
            .authorizeHttpRequests(auth -> auth
                // Tài nguyên tĩnh và trang công khai
                .requestMatchers(
                    "/css/**", 
                    "/js/**", 
                    "/images/**", 
                    "/webjars/**", 
                    "/favicon.ico"
                ).permitAll()
                // Đường dẫn đăng nhập, đăng ký và xử lý auth
                .requestMatchers(
                    "/", 
                    "/login", 
                    "/register", 
                    "/register/**",
                    "/password/**",
                    "/auth/**", 
                    "/error/**"
                ).permitAll()
                // Khu vực quản trị hệ thống dành riêng cho ADMIN
                // hasRole("ADMIN") khớp với authority ROLE_ADMIN do CustomUserDetailsService tạo.
                .requestMatchers("/admin/**").hasRole("ADMIN")
                // Tất cả các chức năng nghiệp vụ còn lại bắt buộc phải đăng nhập
                .anyRequest().authenticated()
            )
            // 2. Cấu hình Form Login
            .formLogin(form -> form
                .loginPage("/login")
                .loginProcessingUrl("/login")
                // Hai tên tham số này phải khớp name của input trong templates/auth/login.html.
                .usernameParameter("email")
                .passwordParameter("password")
                .successHandler(notificationEmailSuccessHandler)
                .failureHandler((request, response, exception) -> {
                    loginAttempts.failed(request.getRemoteAddr());
                    response.sendRedirect("/login?error=true");
                })
                .permitAll()
            )
            // 3. Đăng xuất bằng POST để Spring Security kiểm tra CSRF như các form khác.
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout=true")
                .invalidateHttpSession(true)
                .clearAuthentication(true)
                .deleteCookies("JSESSIONID")
                .permitAll()
            );

        // Bảo mật CSRF được giữ nguyên mặc định theo chuẩn Spring Security
        return http.build();
    }
}
