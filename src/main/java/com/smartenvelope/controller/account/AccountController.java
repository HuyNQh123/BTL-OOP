package com.smartenvelope.controller.account;

import com.smartenvelope.dto.account.AccountRequest;
import com.smartenvelope.dto.account.AccountTransferRequest;
import com.smartenvelope.enums.AccountType;
import com.smartenvelope.service.AccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.math.BigDecimal;

/**
 * Controller xử lý các chức năng quản lý tài khoản nguồn tiền (tiền mặt, ngân hàng, ví điện tử).
 * Phụ trách bởi: Thành viên 2.
 */
@Controller
@RequiredArgsConstructor
@RequestMapping("/accounts")
public class AccountController {
    private final AccountService accountService;

    @GetMapping
    public String list(Model model) {
        var accounts = accountService.getCurrentWorkspaceAccounts();
        model.addAttribute("accounts", accounts);
        model.addAttribute("balanceSummary", accountService.getBalanceSummary());
        model.addAttribute("activeAccounts", accounts.stream().filter(com.smartenvelope.dto.account.AccountResponse::active).toList());
        model.addAttribute("accountTransfers", accountService.getRecentTransfers());
        model.addAttribute("reconciliations", accountService.getRecentReconciliations());
        model.addAttribute("transferRequest", new AccountTransferRequest(null, null, null, ""));
        return "account/list";
    }

    @PostMapping("/transfer")
    public String transfer(@Valid @ModelAttribute AccountTransferRequest request, BindingResult result, RedirectAttributes redirect) {
        if (result.hasErrors()) { redirect.addFlashAttribute("errorMessage", "Thông tin chuyển khoản chưa hợp lệ."); return "redirect:/accounts"; }
        try { accountService.transfer(request); redirect.addFlashAttribute("successMessage", "Đã chuyển tiền giữa hai tài khoản."); }
        catch (IllegalArgumentException ex) { redirect.addFlashAttribute("errorMessage", ex.getMessage()); }
        return "redirect:/accounts";
    }

    @PostMapping("/{id}/archive")
    public String archive(@PathVariable Long id, RedirectAttributes redirect) {
        try { accountService.archive(id); redirect.addFlashAttribute("successMessage", "Đã lưu trữ tài khoản."); }
        catch (IllegalArgumentException ex) { redirect.addFlashAttribute("errorMessage", ex.getMessage()); }
        return "redirect:/accounts";
    }

    @PostMapping("/{id}/restore")
    public String restore(@PathVariable Long id, RedirectAttributes redirect) {
        try { accountService.restore(id); redirect.addFlashAttribute("successMessage", "Đã mở lại tài khoản."); }
        catch (IllegalArgumentException ex) { redirect.addFlashAttribute("errorMessage", ex.getMessage()); }
        return "redirect:/accounts";
    }

    @PostMapping("/{id}/reconcile")
    public String reconcile(@PathVariable Long id, @RequestParam BigDecimal actualBalance,
            @RequestParam(required = false) String note, RedirectAttributes redirect) {
        try { accountService.reconcile(id, actualBalance, note); redirect.addFlashAttribute("successMessage", "Đã đối chiếu số dư và lưu lịch sử điều chỉnh."); }
        catch (IllegalArgumentException ex) { redirect.addFlashAttribute("errorMessage", ex.getMessage()); }
        return "redirect:/accounts";
    }

    @GetMapping("/new")
    public String form(Model model) {
        model.addAttribute("accountRequest", new AccountRequest("", AccountType.CASH, BigDecimal.ZERO));
        model.addAttribute("accountTypes", java.util.List.of(AccountType.CASH, AccountType.BANK, AccountType.SAVINGS));
        return "account/form";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        var account = accountService.getAccount(id);
        model.addAttribute("accountRequest", new AccountRequest(account.getName(), account.getType(), account.getBalance()));
        model.addAttribute("accountTypes", java.util.List.of(AccountType.CASH, AccountType.BANK, AccountType.SAVINGS));
        model.addAttribute("editing", true);
        model.addAttribute("accountId", id);
        return "account/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute AccountRequest accountRequest, BindingResult result, Model model,
                         RedirectAttributes redirect) {
        if (result.hasErrors()) {
            model.addAttribute("accountTypes", java.util.List.of(AccountType.CASH, AccountType.BANK, AccountType.SAVINGS));
            return "account/form";
        }
        try {
            accountService.createAccount(accountRequest);
            redirect.addFlashAttribute("successMessage", "Tài khoản đã được tạo.");
            return "redirect:/accounts";
        } catch (IllegalArgumentException ex) {
            model.addAttribute("accountTypes", AccountType.values());
            model.addAttribute("errorMessage", ex.getMessage());
            return "account/form";
        }
    }

    @PostMapping("/{id}/edit")
    public String edit(@PathVariable Long id, @Valid @ModelAttribute AccountRequest request,
            BindingResult result, Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            model.addAttribute("accountTypes", java.util.List.of(AccountType.CASH, AccountType.BANK, AccountType.SAVINGS));
            model.addAttribute("editing", true); model.addAttribute("accountId", id); return "account/form";
        }
        try { accountService.updateAccount(id, request); redirect.addFlashAttribute("successMessage", "Đã cập nhật thông tin tài khoản."); return "redirect:/accounts"; }
        catch (IllegalArgumentException ex) {
            model.addAttribute("accountTypes", java.util.List.of(AccountType.CASH, AccountType.BANK, AccountType.SAVINGS));
            model.addAttribute("editing", true); model.addAttribute("accountId", id); model.addAttribute("errorMessage", ex.getMessage()); return "account/form";
        }
    }
}

