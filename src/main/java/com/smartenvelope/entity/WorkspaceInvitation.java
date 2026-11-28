package com.smartenvelope.entity;

import com.smartenvelope.enums.InvitationStatus;
import com.smartenvelope.enums.MemberRole;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDateTime;

/**
 * Entity đại diện cho lời mời tham gia Quỹ chung (Workspace) qua email.
 * Phụ trách bởi: Thành viên 1.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "workspace_invitations")
public class WorkspaceInvitation {

    // Bản ghi lời mời độc lập với memberships; tạo tại WorkspaceInvitationService.inviteMember.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workspace_id", nullable = false)
    private Workspace workspace;

    @Column(name = "email", nullable = false, length = 100)
    @Setter(AccessLevel.NONE)
    private String email;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invited_by_id", nullable = false)
    private User invitedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private MemberRole role = MemberRole.VIEWER;

    @Column(name = "token", nullable = false, unique = true, length = 100)
    // Link /invitations/join?token=... dùng token để tìm đúng lời mời.
    private String token;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private InvitationStatus status = InvitationStatus.PENDING;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public WorkspaceInvitation(Workspace workspace, String email, User invitedBy, MemberRole role, String token, LocalDateTime expiresAt) {
        this.workspace = workspace;
        this.email = email != null ? email.toLowerCase().trim() : null;
        this.invitedBy = invitedBy;
        this.role = role != null ? role : MemberRole.VIEWER;
        this.token = token;
        this.expiresAt = expiresAt;
        this.status = InvitationStatus.PENDING;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = InvitationStatus.PENDING;
        }
        if (this.role == null) {
            this.role = MemberRole.VIEWER;
        }
        if (this.email != null) {
            this.email = this.email.toLowerCase().trim();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isExpired() {
        return expiresAt != null && LocalDateTime.now().isAfter(expiresAt);
    }

    public boolean canBeAccepted() {
        // Service gọi lại khi POST chấp nhận; việc GET xem link không đủ để gia nhập.
        return status == InvitationStatus.PENDING && !isExpired();
    }

    public void setEmail(String email) {
        this.email = email != null ? email.toLowerCase().trim() : null;
    }

}

