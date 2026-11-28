package com.smartenvelope.controller.advice;

import com.smartenvelope.entity.User;
import com.smartenvelope.entity.Workspace;
import com.smartenvelope.service.CurrentUserService;
import com.smartenvelope.service.AlertService;
import com.smartenvelope.service.BudgetStreakService;
import com.smartenvelope.service.WorkspaceContextService;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.Collections;
import java.util.List;

/**
 * ControllerAdvice nạp các thuộc tính dùng chung vào Model cho toàn bộ các trang giao diện Thymeleaf:
 * - currentUser: Thực thể User đang đăng nhập.
 * - currentWorkspace: Đối tượng Workspace hiện tại đang được chọn.
 * - currentWorkspaceId: ID của Workspace hiện tại.
 * - availableWorkspaces: Danh sách tất cả các Quỹ mà người dùng có quyền truy cập.
 *
 * Giúp Thành viên 2, 3, 4, 5 khi viết Controller không cần phải tự thêm các thuộc tính này vào Model lặp đi lặp lại.
 * Phụ trách bởi: Thành viên 1.
 */
@ControllerAdvice
public class GlobalModelAttributeAdvice {

    private final CurrentUserService currentUserService;
    private final WorkspaceContextService workspaceContextService;
    private final AlertService alertService;
    private final BudgetStreakService budgetStreakService;

    public GlobalModelAttributeAdvice(CurrentUserService currentUserService,
                                      WorkspaceContextService workspaceContextService,
                                      AlertService alertService,
                                      BudgetStreakService budgetStreakService) {
        this.currentUserService = currentUserService;
        this.workspaceContextService = workspaceContextService;
        this.alertService = alertService;
        this.budgetStreakService = budgetStreakService;
    }

    @ModelAttribute("currentUser")
    public User currentUser() {
        // Thymeleaf nhận currentUser ở mọi trang MVC mà controller không phải addAttribute lại.
        if (!currentUserService.isAuthenticated()) {
            return null;
        }
        try {
            return currentUserService.getCurrentUser();
        } catch (Exception ignored) {
            return null;
        }
    }

    @ModelAttribute("currentWorkspace")
    public Workspace currentWorkspace() {
        // Header dùng tên quỹ hiện tại; WorkspaceContextService kiểm tra lại session trước khi trả về.
        if (!currentUserService.isAuthenticated()) {
            return null;
        }
        try {
            return workspaceContextService.getCurrentWorkspace();
        } catch (Exception ignored) {
            return null;
        }
    }

    @ModelAttribute("currentWorkspaceId")
    public Long currentWorkspaceId() {
        if (!currentUserService.isAuthenticated()) {
            return null;
        }
        try {
            return workspaceContextService.getCurrentWorkspaceId();
        } catch (Exception ignored) {
            return null;
        }
    }

    @ModelAttribute("availableWorkspaces")
    public List<Workspace> availableWorkspaces() {
        // Dropdown đổi quỹ chỉ chứa các quỹ có Membership ACCEPTED của người đăng nhập.
        if (!currentUserService.isAuthenticated()) {
            return Collections.emptyList();
        }
        try {
            return workspaceContextService.getAvailableWorkspaces();
        } catch (Exception ignored) {
            return Collections.emptyList();
        }
    }

    @ModelAttribute("unreadNotificationCount")
    public long unreadNotificationCount() {
        // Chỉ số thông báo thuộc AlertService của TV4, được thêm chung vào header.
        if (!currentUserService.isAuthenticated()) {
            return 0;
        }
        try {
            return alertService.getUnreadNotificationCount();
        } catch (Exception ignored) {
            return 0;
        }
    }

    @ModelAttribute("budgetStreakDays")
    public int budgetStreakDays() {
        if (!currentUserService.isAuthenticated()) {
            return 0;
        }
        try {
            return budgetStreakService.getCurrentStreak(currentUserService.getCurrentUserId(),
                    workspaceContextService.getCurrentWorkspaceId());
        } catch (Exception ignored) {
            return 0;
        }
    }
}

