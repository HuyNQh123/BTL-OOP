package com.smartenvelope.controller.account;

import com.smartenvelope.enums.CategoryType;
import com.smartenvelope.enums.BudgetGroup;
import com.smartenvelope.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
@RequestMapping("/categories")
public class PersonalCategoryController {
    private final CategoryService categoryService;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("categories", categoryService.getPersonalCategories());
        model.addAttribute("categoryTypes", CategoryType.values());
        model.addAttribute("budgetGroups", BudgetGroup.values());
        model.addAttribute("categoryType", CategoryType.EXPENSE);
        return "category/list";
    }

    @PostMapping
    public String create(@RequestParam String name, @RequestParam CategoryType type,
            @RequestParam(defaultValue = "NEEDS") BudgetGroup budgetGroup, RedirectAttributes redirect) {
        try { categoryService.createPersonalCategory(name, type, budgetGroup); redirect.addFlashAttribute("successMessage", "Đã tạo danh mục."); }
        catch (IllegalArgumentException ex) { redirect.addFlashAttribute("errorMessage", ex.getMessage()); }
        return "redirect:/categories";
    }

    @PostMapping("/{id}/deactivate")
    public String deactivate(@PathVariable Long id, RedirectAttributes redirect) {
        categoryService.deactivatePersonalCategory(id);
        redirect.addFlashAttribute("successMessage", "Đã ẩn danh mục; giao dịch cũ vẫn được giữ.");
        return "redirect:/categories";
    }
}
