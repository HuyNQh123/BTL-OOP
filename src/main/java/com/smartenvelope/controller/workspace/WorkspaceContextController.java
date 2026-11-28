package com.smartenvelope.controller.workspace;

import com.smartenvelope.service.WorkspaceContextService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Controller xử lý việc chuyển đổi Không gian tài chính (Workspace Context)
 * trong Session.
 * Đảm bảo tính bảo mật: Chỉ cho phép người dùng chuyển sang Workspace mà họ có
 * quyền truy cập hợp lệ.
 * Phụ trách bởi: Thành viên 1.
 */
@Controller
@RequestMapping("/workspace")
public class WorkspaceContextController {

    private final WorkspaceContextService workspaceContextService;

    public WorkspaceContextController(WorkspaceContextService workspaceContextService) {
        this.workspaceContextService = workspaceContextService;
    }

    /**
     * Endpoint chuyển đổi Workspace đang hoạt động.
     * Sử dụng phương thức POST và yêu cầu xác thực CSRF mặc định của Spring
     * Security.
     *
     * @param workspaceId        ID của Workspace người dùng muốn kích hoạt.
     * @param request            Yêu cầu HTTP hiện tại để lấy Referer chuyển hướng.
     * @param redirectAttributes Chứa thông báo flash sau khi chuyển hướng.
     * @return Chuỗi chuyển hướng (redirect) về trang trước đó hoặc /dashboard.
     */
    @PostMapping("/switch")
    public String switchWorkspace(@RequestParam(name = "workspaceId", required = false) Long workspaceId,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        // ID từ form chỉ là yêu cầu; setCurrentWorkspaceId kiểm tra quỹ tồn tại và membership ACCEPTED.
        if (workspaceId == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Vui lòng chọn một Quỹ tài chính hợp lệ.");
            return determineRedirectUrl(request);
        }

        try {
            workspaceContextService.setCurrentWorkspaceId(workspaceId);
            redirectAttributes.addFlashAttribute("successMessage", "Đã chuyển đổi không gian tài chính thành công!");
        } catch (AccessDeniedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Từ chối truy cập: Bạn không có quyền tham gia vào Quỹ này.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Không thể chuyển đổi Quỹ tài chính: " + ex.getMessage());
        }

        return determineRedirectUrl(request);
    }

    /**
     * Chọn nơi quay lại dựa trên Referer và bỏ qua vài URL có thể gây vòng lặp.
     * Hàm hiện chưa kiểm tra Referer có cùng origin, nên không xem nó là URL đã được xác thực.
     */
    private String determineRedirectUrl(HttpServletRequest request) {
        // Sau khi đổi quỹ, quay về Referer nếu không nằm trong các đường dẫn bị loại trừ.
        String referer = request.getHeader("Referer");
        if (referer != null && !referer.isBlank()
                && !referer.contains("/workspace/switch")
                && !referer.contains("/login")
                && !referer.contains("/register")) {
            return "redirect:" + referer;
        }
        return "redirect:/dashboard";
    }
}
