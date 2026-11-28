package com.smartenvelope.entity;

import com.smartenvelope.enums.WorkspaceType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDateTime;

/**
 * Entity đại diện cho không gian quản lý tài chính (cá nhân hoặc quỹ chung/gia đình).
 * Phụ trách bởi: Thành viên 1 & Thành viên 2.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "workspaces")
public class Workspace {

    // Một User có thể sở hữu nhiều Workspace, nhưng quyền truy cập vẫn dựa vào Membership.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    // PERSONAL được tạo lúc đăng ký; SHARED được tạo qua /workspaces/create.
    private WorkspaceType type = WorkspaceType.PERSONAL;

    @Column(name = "description", length = 255)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false)
    // Khi chuyển OWNER, WorkspaceService đổi cả owner_id và các Membership.role liên quan.
    private User owner;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public Workspace(String name, WorkspaceType type, String description, User owner) {
        this.name = name;
        this.type = type;
        this.description = description;
        this.owner = owner;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.type == null) {
            this.type = WorkspaceType.PERSONAL;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

}

