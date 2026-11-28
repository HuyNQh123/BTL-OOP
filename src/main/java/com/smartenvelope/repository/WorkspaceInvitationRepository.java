package com.smartenvelope.repository;

import com.smartenvelope.entity.WorkspaceInvitation;
import com.smartenvelope.enums.InvitationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository thao tác dữ liệu với bảng workspace_invitations. Phụ trách bởi:
 * Thành viên 1.
 */
public interface WorkspaceInvitationRepository extends JpaRepository<WorkspaceInvitation, Long> {

    // Link email tìm lời mời theo token; service vẫn kiểm tra email người đăng nhập và hạn dùng.
    Optional<WorkspaceInvitation> findByToken(String token);

    List<WorkspaceInvitation> findByEmailAndStatusOrderByCreatedAtDesc(String email,
            InvitationStatus status);

    List<WorkspaceInvitation> findByWorkspaceIdAndStatusOrderByCreatedAtDesc(Long workspaceId,
            InvitationStatus status);

    List<WorkspaceInvitation> findByWorkspaceIdOrderByCreatedAtDesc(Long workspaceId);

    Optional<WorkspaceInvitation> findByWorkspaceIdAndEmailAndStatus(Long workspaceId, String email,
            InvitationStatus status);

    // Chặn lời mời PENDING còn hiệu lực bị trùng cho cùng quỹ và email.
    boolean existsByWorkspaceIdAndEmailAndStatusAndExpiresAtAfter(Long workspaceId, String email,
            InvitationStatus status, LocalDateTime now);
}
