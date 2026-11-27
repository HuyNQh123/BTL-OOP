package com.smartenvelope.controller.transaction;

import com.smartenvelope.dto.transaction.TransactionRequest;
import com.smartenvelope.enums.TransactionType;
import com.smartenvelope.service.TransactionService;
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
import java.time.LocalDate;
import java.time.ZoneId;
import com.smartenvelope.enums.TransactionStatus;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import java.nio.charset.StandardCharsets;

/**
 * Controller xử lý các chức năng ghi nhận giao dịch thu, chi và chuyển tiền.
 * Phụ trách bởi: Thành viên 3.
 */
@Controller
@RequiredArgsConstructor
@RequestMapping("/transactions")
public class TransactionController {
    private final TransactionService transactionService;

    @GetMapping
    public String list(@RequestParam(required = false) LocalDate startDate,
                       @RequestParam(required = false) LocalDate endDate,
                       @RequestParam(required = false) TransactionType type,
                       @RequestParam(required = false) Long accountId,
                       @RequestParam(required = false) TransactionStatus status,
                       @RequestParam(required = false) String keyword,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        int pageNumber = Math.max(0, page);
        var results = transactionService.searchTransactions(startDate, endDate, type, accountId, status,
                keyword, PageRequest.of(pageNumber, 30, Sort.unsorted()));
        model.addAttribute("transactionPage", results);
        model.addAttribute("transactions", results.getContent());
        model.addAttribute("accounts", transactionService.getCurrentWorkspaceAccounts());
        model.addAttribute("transactionTypes", TransactionType.values());
        model.addAttribute("transactionStatuses", TransactionStatus.values());
        model.addAttribute("startDate", startDate);
        model.addAttribute("endDate", endDate);
        model.addAttribute("selectedType", type);
        model.addAttribute("selectedAccountId", accountId);
        model.addAttribute("selectedStatus", status);
        model.addAttribute("keyword", keyword);
        model.addAttribute("page", pageNumber);
        return "transaction/list";
    }

    @GetMapping("/export.csv")
    public ResponseEntity<byte[]> exportCsv(@RequestParam(required = false) LocalDate startDate,
            @RequestParam(required = false) LocalDate endDate, @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) Long accountId, @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) String keyword) {
        StringBuilder csv = new StringBuilder("ID,Date,Type,Category,Account,Amount,Status,Note\r\n");
        int exportPage = 0;
        org.springframework.data.domain.Page<com.smartenvelope.dto.transaction.TransactionResponse> rows;
        do {
            rows = transactionService.searchTransactions(startDate, endDate, type, accountId, status, keyword,
                    PageRequest.of(exportPage++, 1000, Sort.unsorted()));
            for (var row : rows.getContent()) csv.append(row.id()).append(',').append(csv(row.transactionDate().toString())).append(',')
                    .append(csv(row.type().name())).append(',').append(csv(row.categoryName())).append(',')
                    .append(csv(row.accountName())).append(',').append(row.amount().toPlainString()).append(',')
                    .append(csv(row.status().name())).append(',').append(csv(row.note())).append("\r\n");
        } while (rows.hasNext());
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=transactions.csv")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(("\uFEFF" + csv).getBytes(StandardCharsets.UTF_8));
    }

    private String csv(String value) {
        if (value == null) return "\"\"";
        String safe = value.replaceAll("^[\\s]*[=+@-]", "'");
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    @GetMapping("/new")
    public String form(Model model) {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        TransactionType defaultType = transactionService.hasConfirmedBudgetFor(today)
                ? TransactionType.EXPENSE : TransactionType.INCOME;
        prepareForm(model, new TransactionRequest(defaultType, null, null, null, null, null, today, ""));
        return "transaction/form";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        prepareForm(model, transactionService.getTransactionRequestForEdit(id));
        model.addAttribute("editing", true);
        model.addAttribute("transactionId", id);
        model.addAttribute("formTitle", "Điều chỉnh giao dịch");
        return "transaction/form";
    }

    @PostMapping("/{id}/edit")
    public String edit(@PathVariable Long id, @Valid @ModelAttribute TransactionRequest request,
                       BindingResult result, Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            prepareForm(model, request);
            model.addAttribute("editing", true);
            model.addAttribute("transactionId", id);
            model.addAttribute("formTitle", "Điều chỉnh giao dịch");
            return "transaction/form";
        }
        try {
            transactionService.replaceTransaction(id, request);
            redirect.addFlashAttribute("successMessage", "Đã ghi điều chỉnh và lưu giao dịch thay thế vào lịch sử.");
            return "redirect:/transactions";
        } catch (IllegalArgumentException ex) {
            prepareForm(model, request);
            model.addAttribute("editing", true);
            model.addAttribute("transactionId", id);
            model.addAttribute("formTitle", "Điều chỉnh giao dịch");
            model.addAttribute("errorMessage", ex.getMessage());
            return "transaction/form";
        }
    }

    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            transactionService.cancelTransaction(id);
            redirect.addFlashAttribute("successMessage", "Đã hủy giao dịch và hoàn tác số dư; lịch sử vẫn được giữ.");
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/transactions";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute TransactionRequest transactionRequest, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            prepareForm(model, transactionRequest);
            return "transaction/form";
        }
        try {
            transactionService.createTransaction(transactionRequest);
            if (transactionRequest.type() == TransactionType.INCOME) {
                redirect.addFlashAttribute("successMessage",
                        "Đã ghi nhận thu nhập. Hãy phân bổ khoản tiền mới tại trang ngân sách.");
                return "redirect:/budgets";
            }
            if (transactionRequest.type() == TransactionType.EXPENSE) {
                BigDecimal hours = transactionService.effortHoursForCurrentUser(transactionRequest.amount());
                if (hours.signum() > 0) {
                    String amount = java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("vi-VN"))
                            .format(transactionRequest.amount());
                    redirect.addFlashAttribute("successMessage", "Đã ghi nhận khoản chi " + amount
                            + " ₫. Khoản chi này tương đương khoảng "
                            + hours.stripTrailingZeros().toPlainString() + " giờ làm theo mức thu nhập/giờ bạn đã cài đặt."
                            + (transactionRequest.envelopeId() == null && transactionRequest.sourceEnvelopeId() == null
                                    ? " Khoản chi được ghi nhận ngoài phong bì vì danh mục chưa có phong bì trong kỳ."
                                    : ""));
                    return "redirect:/transactions";
                }
            }
            redirect.addFlashAttribute("successMessage", transactionRequest.type() == TransactionType.EXPENSE
                    && transactionRequest.envelopeId() == null && transactionRequest.sourceEnvelopeId() == null
                    ? "Giao dịch đã được ghi nhận ngoài phong bì vì danh mục chưa có phong bì trong kỳ."
                    : "Giao dịch đã được ghi nhận.");
            return "redirect:/transactions";
        } catch (IllegalArgumentException ex) {
            prepareForm(model, transactionRequest);
            model.addAttribute("errorMessage", ex.getMessage());
            return "transaction/form";
        }
    }

    private void prepareForm(Model model, TransactionRequest request) {
        LocalDate transactionDate = request.transactionDate() != null ? request.transactionDate()
                : LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        model.addAttribute("transactionRequest", request);
        model.addAttribute("accounts", transactionService.getCurrentWorkspaceAccounts());
        model.addAttribute("envelopes", transactionService.getCurrentWorkspaceEnvelopes());
        model.addAttribute("categories", transactionService.getAvailableCategories());
        model.addAttribute("transactionTypes", TransactionType.values());
        model.addAttribute("hourlyWage", transactionService.getHourlyWageForCurrentUser());
        model.addAttribute("hasConfirmedBudget", transactionService.hasConfirmedBudgetFor(transactionDate));
    }
}

