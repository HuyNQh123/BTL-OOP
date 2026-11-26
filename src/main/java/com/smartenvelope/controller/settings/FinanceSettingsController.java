package com.smartenvelope.controller.settings;

import com.smartenvelope.dto.settings.FinanceSettingsRequest;
import com.smartenvelope.service.FinanceSettingsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
@RequestMapping("/settings/finance")
public class FinanceSettingsController {

    private final FinanceSettingsService financeSettingsService;

    // Mở trang
    @GetMapping
    public String form(
            @RequestParam(defaultValue = "false")
            boolean edit, Model model) {

        // Service lấy cài đặt của user hiện tại.
        // FinanceSettingsRequest.from(...) chuyển entity sang đối tượng dùng
        // cho form, rồi đưa vào Model dưới tên settings để trang HTML hiển thị
        // các giá trị.
        model.addAttribute("settings",
                FinanceSettingsRequest.from(financeSettingsService.getCurrentSettings()));

        // Quyết định trang có mở ở chế độ chỉnh sửa hay không
        model.addAttribute("editMode", edit || !financeSettingsService.hasCurrentSettings());
        return "settings/finance";
    }

    // Nhận form
    @PostMapping
    public String update(
            @Valid
            FinanceSettingsRequest settings, BindingResult result, Model model,
            RedirectAttributes redirectAttributes) {

        // Nếu có lỗi
        if (result.hasErrors()) {

            model.addAttribute("settings", settings);

            model.addAttribute("editMode", true);

            return "settings/finance";
        }

        // Nếu hợp lệ, controller gọi updateCurrentSettings(settings) để lưu
        financeSettingsService.updateCurrentSettings(settings);

        redirectAttributes.addFlashAttribute("successMessage", "Cài đặt tài chính đã được lưu.");

        return "redirect:/settings/finance";
    }
}
