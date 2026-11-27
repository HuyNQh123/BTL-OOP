package com.smartenvelope.controller.savings;

import com.smartenvelope.dto.savings.SavingsGoalRequest;
import com.smartenvelope.service.SavingsGoalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;

/**
 * Controller xử lý các chức năng quản lý mục tiêu tiết kiệm và heo đất điện tử.
 * Phụ trách bởi: Thành viên 4.
 */
@Controller
@RequestMapping("/savings")
@RequiredArgsConstructor
public class SavingsGoalController {

    private final SavingsGoalService savingsGoalService;

    @GetMapping
    public String list(Model model) {

        model.addAttribute("goals", savingsGoalService.getGoals());

        model.addAttribute("piggyBankBalance", savingsGoalService.getPiggyBankBalance());
        model.addAttribute("surplusInfo", savingsGoalService.getPreviousMonthSurplusInfo());
        model.addAttribute("depositSources", savingsGoalService.getDepositSources());

        return "savings/list";
    }

    @GetMapping("/new")
    public String form(Model model) {

        model.addAttribute("savingsGoalRequest",
                new SavingsGoalRequest(null, null, null, null));
        return "savings/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute SavingsGoalRequest savingsGoalRequest,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {

        if (bindingResult.hasErrors()) {

            return "savings/form";
        }
        try {

            savingsGoalService.createGoal(savingsGoalRequest);

            redirectAttributes.addFlashAttribute("successMessage", "Mục tiêu tiết kiệm đã được tạo.");

            return "redirect:/savings";

        } catch (IllegalArgumentException ex) {

            model.addAttribute("errorMessage", ex.getMessage());

            return "savings/form";
        }
    }

    @PostMapping("/{id}/deposit")
    public String deposit(@PathVariable Long id, @RequestParam BigDecimal amount,
            @RequestParam Long sourceEnvelopeId,
            RedirectAttributes redirectAttributes) {

        try {

            savingsGoalService.deposit(id, amount, sourceEnvelopeId);

            redirectAttributes.addFlashAttribute("successMessage", "Đã cập nhật khoản tiết kiệm.");

        } catch (IllegalArgumentException ex) {

            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }

        return "redirect:/savings";
    }

    @PostMapping("/{id}/withdraw")
    public String withdraw(@PathVariable Long id, @RequestParam BigDecimal amount, RedirectAttributes redirectAttributes) {
        try {
            savingsGoalService.withdraw(id, amount);
            redirectAttributes.addFlashAttribute("successMessage", "Đã rút khoản tiết kiệm và giải phóng số tiền đã dành riêng.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/savings";
    }

    @PostMapping("/{id}/sweep-surplus")
    public String sweepSurplus(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            BigDecimal transferred = savingsGoalService.sweepPreviousMonthSurplus(id);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã chuyển " + java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(transferred)
                            + " ₫ tiền dư tháng trước vào mục tiêu tiết kiệm.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/savings";
    }
}
