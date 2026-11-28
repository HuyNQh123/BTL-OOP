package com.smartenvelope.entity;

import com.smartenvelope.enums.Role;
import com.smartenvelope.enums.UserStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDateTime;

/**
 * Entity đại diện cho người dùng trong hệ thống SmartEnvelope.
 * Quản lý thông tin đăng nhập, hồ sơ, vai trò hệ thống và trạng thái tài khoản.
 * Phụ trách bởi: Thành viên 1 (Auth & User Management).
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "users")
public class User {

    // ID DB cấp sau userRepository.save; các bảng quỹ và thành viên tham chiếu ID này.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "username", nullable = false, unique = true, length = 50)
    private String username;

    @Column(name = "password", nullable = false, length = 255)
    // UserService.register lưu chuỗi BCrypt, không lưu mật khẩu gốc từ form.
    private String password;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(name = "email", nullable = false, unique = true, length = 100)
    private String email;

    @Column(name = "notification_email", length = 100)
    private String notificationEmail;

    @Column(name = "notification_email_verified", nullable = false)
    private boolean notificationEmailVerified = false;

    @Column(name = "notification_email_code_hash", length = 64)
    private String notificationEmailCodeHash;

    @Column(name = "notification_email_code_expires_at")
    private LocalDateTime notificationEmailCodeExpiresAt;

    @Column(name = "notification_email_code_sent_at")
    private LocalDateTime notificationEmailCodeSentAt;

    @Column(name = "notification_email_code_attempts", nullable = false)
    private int notificationEmailCodeAttempts = 0;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "avatar_url", length = 255)
    private String avatarUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    // Vai trò toàn hệ thống USER/ADMIN, khác Membership.role trong từng quỹ.
    private Role role = Role.USER;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    // Admin khóa bằng LOCKED; CustomUserDetailsService kiểm tra khi đăng nhập.
    private UserStatus status = UserStatus.ACTIVE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public User(String username, String password, String fullName, String email, Role role) {
        this.username = username;
        this.password = password;
        this.fullName = fullName;
        this.email = email;
        this.role = role;
        this.status = UserStatus.ACTIVE;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.role == null) {
            this.role = Role.USER;
        }
        if (this.status == null) {
            this.status = UserStatus.ACTIVE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

}
