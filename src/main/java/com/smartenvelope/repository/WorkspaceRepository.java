package com.smartenvelope.repository;

import com.smartenvelope.entity.Workspace;
import com.smartenvelope.enums.WorkspaceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * Repository thao tác dữ liệu với bảng workspaces. Phụ trách bởi: Thành viên 1
 * & Thành viên 2.
 */
public interface WorkspaceRepository extends JpaRepository<Workspace, Long> {

    List<Workspace> findByOwnerId(Long ownerId);

    List<Workspace> findByOwnerIdAndType(Long ownerId, WorkspaceType type);

    // JOIN Membership để lấy quỹ đang tham gia; chỉ nhận status ACCEPTED, không chỉ dựa owner_id.
    @Query("SELECT w FROM Workspace w JOIN Membership m ON m.workspace.id = w.id WHERE m.user.id = :userId AND m.status = com.smartenvelope.enums.MembershipStatus.ACCEPTED")
    List<Workspace> findWorkspacesJoinedByUser(
            @Param("userId")
            Long userId);
}
