package com.smartenvelope.repository;

import com.smartenvelope.entity.User;
import com.smartenvelope.enums.Role;
import com.smartenvelope.enums.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Repository thao tác dữ liệu với bảng users. Phụ trách bởi: Thành viên 1 (Auth
 * & User Management).
 */
public interface UserRepository extends JpaRepository<User, Long> {

    // Spring Data JPA tự tạo truy vấn từ tên hàm; không cần viết SQL cho các phép tìm đơn giản.
    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    List<User> findByRole(Role role);

    List<User> findByStatus(UserStatus status);

    long countByRoleAndStatus(Role role, UserStatus status);

    @Query("SELECT u FROM User u WHERE " + "(:keyword IS NULL OR :keyword = '' OR "
            + " LOWER(u.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
            + " LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
            + " LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%'))) AND "
            + "(:role IS NULL OR u.role = :role) AND " + "(:status IS NULL OR u.status = :status)")
    // Trang /admin/users: từ khóa tìm trên họ tên/email/username, rồi lọc role/status và phân trang.
    Page<User> findBySearchFilter(
            @Param("keyword")
            String keyword,
            @Param("role")
            Role role,
            @Param("status")
            UserStatus status, Pageable pageable);
}
