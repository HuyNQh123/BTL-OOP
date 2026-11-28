package com.smartenvelope.service;

import com.smartenvelope.dto.auth.RegisterRequest;
import com.smartenvelope.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserService userService;

    // Controller đăng ký đi qua lớp này; UserService mới thực hiện kiểm tra và ghi dữ liệu.
    public boolean existsByEmail(String email) { return userService.existsByEmail(email); }
    public boolean existsByUsername(String username) { return userService.existsByUsername(username); }

    // Cùng một transaction sẽ tạo User, quỹ cá nhân, Membership OWNER và cài đặt mặc định.
    @Transactional
    public User register(RegisterRequest request) { return userService.register(request); }
}

