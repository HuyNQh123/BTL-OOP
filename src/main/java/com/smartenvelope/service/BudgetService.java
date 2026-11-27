package com.smartenvelope.service;

import com.smartenvelope.dto.budget.*;
import com.smartenvelope.entity.*;
import com.smartenvelope.enums.*;
import com.smartenvelope.exception.ResourceNotFoundException;
import com.smartenvelope.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Service xử lý nghiệp vụ ngân sách và quy tắc tài chính (ví dụ quy tắc
 * 50/30/20, thiết lập hạn mức tổng). Phụ trách bởi: Thành viên 4.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BudgetService {

    private final BudgetPeriodRepository budgetRepository;
    private final EnvelopeRepository envelopeRepository;
    private final WorkspaceContextService workspaceContext;
    private final AccountRepository accountRepository;
    private final PiggyBankRepository piggyBankRepository;
    private final TransactionRepository transactionRepository;
    private final EnvelopeTransferRepository transferRepository;
    private final PiggyBankEntryRepository piggyBankEntryRepository;
    private final UserFinanceSettingsRepository settingsRepository;
    private final CurrentUserService currentUserService;
    private final CategoryRepository categoryRepository;

    public BigDecimal getExpectedSalary() {
        return settingsRepository.findByUserId(currentUserService.getCurrentUserId())
                .map(UserFinanceSettings::getExpectedSalary).orElse(BigDecimal.ZERO);
    }

    /** Recommends category allocation from up to the three latest confirmed periods in this workspace. */
    public Map<String, BigDecimal> suggestAllocations(BigDecimal income) {
        if (income == null || income.signum() <= 0) return Map.of();
        if (income.stripTrailingZeros().scale() > 0)
            throw new IllegalArgumentException("Tiền gợi ý phải là số nguyên đồng Việt Nam.");
        String rule = settingsRepository.findByUserId(currentUserService.getCurrentUserId())
                .map(UserFinanceSettings::getDefaultRule).orElse("50/30/20");
        List<BudgetPeriod> history = budgetRepository
                .findByWorkspaceIdOrderByYearDescMonthDesc(workspaceContext.getCurrentWorkspaceId()).stream()
                .filter(period -> period.getStatus() == BudgetStatus.CONFIRMED)
                .limit(3).toList();
        if ("50/30/20".equals(rule)) return suggestBy503020(income, history);
        if (history.isEmpty()) return Map.of();

        Map<String, BigDecimal> categoryTotals = new LinkedHashMap<>();
        BigDecimal historicalAllocations = BigDecimal.ZERO;
        for (BudgetPeriod period : history) {
            for (Envelope envelope : envelopeRepository.findByBudgetPeriodId(period.getId())) {
                String category = envelope.getCategory().getName();
                categoryTotals.merge(category, envelope.getAllocatedAmount(), BigDecimal::add);
                historicalAllocations = historicalAllocations.add(envelope.getAllocatedAmount());
            }
        }
        if (historicalAllocations.signum() <= 0) return Map.of();

        BigDecimal total = historicalAllocations;
        Map<String, BigDecimal> exact = new LinkedHashMap<>();
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        BigDecimal roundedTotal = BigDecimal.ZERO;
        for (var entry : categoryTotals.entrySet()) {
            BigDecimal share = entry.getValue().multiply(income).divide(total, 12, RoundingMode.HALF_UP);
            exact.put(entry.getKey(), share);
            BigDecimal rounded = share.setScale(0, RoundingMode.DOWN);
            result.put(entry.getKey(), rounded);
            roundedTotal = roundedTotal.add(rounded);
        }
        int remaining = income.subtract(roundedTotal).intValue();
        exact.entrySet().stream().sorted((left, right) -> right.getValue().remainder(BigDecimal.ONE)
                        .compareTo(left.getValue().remainder(BigDecimal.ONE)))
                .limit(Math.max(0, remaining)).forEach(entry -> result.computeIfPresent(entry.getKey(),
                        (key, value) -> value.add(BigDecimal.ONE)));
        return result;
    }

    private Map<String, BigDecimal> suggestBy503020(BigDecimal income, List<BudgetPeriod> history) {
        List<Category> categories = categoryRepository.findAllAvailableForUser(currentUserService.getCurrentUserId()).stream()
                .filter(c -> c.getType() == CategoryType.EXPENSE && Boolean.TRUE.equals(c.getIsActive())).toList();
        if (categories.isEmpty()) return Map.of();
        Map<Long, BigDecimal> historyWeights = new LinkedHashMap<>();
        for (BudgetPeriod period : history) for (Envelope envelope : envelopeRepository.findByBudgetPeriodId(period.getId()))
            historyWeights.merge(envelope.getCategory().getId(), envelope.getAllocatedAmount(), BigDecimal::add);

        Map<BudgetGroup, List<Category>> byGroup = categories.stream().collect(
                java.util.stream.Collectors.groupingBy(Category::getBudgetGroup, LinkedHashMap::new, java.util.stream.Collectors.toList()));
        Map<BudgetGroup, BigDecimal> targets = new LinkedHashMap<>();
        targets.put(BudgetGroup.NEEDS, income.multiply(BigDecimal.valueOf(50)).divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN));
        targets.put(BudgetGroup.WANTS, income.multiply(BigDecimal.valueOf(30)).divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN));
        targets.put(BudgetGroup.SAVINGS, income.subtract(targets.get(BudgetGroup.NEEDS)).subtract(targets.get(BudgetGroup.WANTS)));

        Map<String, BigDecimal> suggestions = new LinkedHashMap<>();
        for (var groupEntry : byGroup.entrySet()) {
            BigDecimal target = targets.getOrDefault(groupEntry.getKey(), BigDecimal.ZERO);
            List<Category> groupCategories = groupEntry.getValue();
            BigDecimal totalWeight = groupCategories.stream().map(c -> historyWeights.getOrDefault(c.getId(), BigDecimal.ZERO))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            boolean useEqualWeights = totalWeight.signum() <= 0;
            if (useEqualWeights) totalWeight = BigDecimal.valueOf(groupCategories.size());
            Map<Category, BigDecimal> exact = new LinkedHashMap<>();
            BigDecimal assigned = BigDecimal.ZERO;
            for (Category category : groupCategories) {
                BigDecimal weight = useEqualWeights ? BigDecimal.ONE : historyWeights.getOrDefault(category.getId(), BigDecimal.ZERO);
                BigDecimal share = weight.multiply(target).divide(totalWeight, 12, RoundingMode.HALF_UP);
                BigDecimal rounded = share.setScale(0, RoundingMode.DOWN);
                exact.put(category, share.subtract(rounded));
                suggestions.merge(category.getName(), rounded, BigDecimal::add);
                assigned = assigned.add(rounded);
            }
            int remainder = target.subtract(assigned).intValueExact();
            exact.entrySet().stream().sorted(Map.Entry.<Category, BigDecimal>comparingByValue().reversed())
                    .limit(remainder).forEach(entry -> suggestions.merge(entry.getKey().getName(), BigDecimal.ONE, BigDecimal::add));
        }
        return suggestions;
    }

    public List<BudgetResponse> getCurrentWorkspaceBudgets() {

        return budgetRepository
                .findByWorkspaceIdOrderByYearDescMonthDesc(workspaceContext.getCurrentWorkspaceId())
                .stream().map(BudgetResponse::new).toList();
    }

    public BudgetPeriod getBudget(Long id) {

        Long workspaceId = workspaceContext.getCurrentWorkspaceId();

        return budgetRepository.findById(id)
                .filter(budget -> budget.getWorkspace().getId().equals(workspaceId))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy kỳ ngân sách."));
    }

    @Transactional
    public BudgetPeriod createBudget(BudgetRequest request) {

        requireEditorRole();

        validateAvailableFunds(request.totalIncome());

        Workspace workspace = workspaceContext.getCurrentWorkspace();

        if (budgetRepository.findByWorkspaceIdAndMonthAndYear(workspace.getId(), request.month(),
                request.year()).isPresent()) {

            throw new IllegalArgumentException("Kỳ ngân sách này đã tồn tại.");
        }

        YearMonth month = YearMonth.of(request.year(), request.month());

        BudgetPeriod budget = new BudgetPeriod(workspace, request.name().trim(),
                month.getMonthValue(), month.getYear(), month.atDay(1), month.atEndOfMonth(),
                request.totalIncome());

        if (request.rolloverPolicy() != null) {

            budget.setRolloverPolicy(request.rolloverPolicy());
        }

        budget = budgetRepository.save(budget);
        restoreClosedFixedEnvelopes(budget);
        return budget;
    }

    /** Restores fixed-envelope balances left behind by the earlier close behavior. */
    private void restoreClosedFixedEnvelopes(BudgetPeriod nextBudget) {
        YearMonth previousMonth = YearMonth.of(nextBudget.getYear(), nextBudget.getMonth()).minusMonths(1);
        BudgetPeriod previousBudget = budgetRepository.findByWorkspaceIdAndMonthAndYear(
                nextBudget.getWorkspace().getId(), previousMonth.getMonthValue(), previousMonth.getYear())
                .filter(period -> period.getStatus() == BudgetStatus.CLOSED)
                .orElse(null);
        if (previousBudget == null) return;

        List<Envelope> fixedEnvelopes = envelopeRepository.findByBudgetPeriodId(previousBudget.getId()).stream()
                .filter(envelope -> Boolean.TRUE.equals(envelope.getFixedEnvelope()))
                .filter(envelope -> envelope.getRemainingAmount().signum() > 0)
                .filter(envelope -> transferRepository.findByFromEnvelopeId(envelope.getId()).stream()
                        .noneMatch(transfer -> transfer.getReason() == TransferReason.CARRY_FORWARD))
                .toList();
        BigDecimal carryTotal = fixedEnvelopes.stream().map(Envelope::getRemainingAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (carryTotal.compareTo(nextBudget.getTotalIncome()) > 0)
            throw new IllegalArgumentException("Số dư phong bì cố định tháng trước là " + formatVnd(carryTotal)
                    + " ₫, lớn hơn tiền khả dụng kỳ mới. Hãy kiểm tra khoản đã nạp vào heo đất rồi thử lại.");

        for (Envelope oldEnvelope : fixedEnvelopes) {
            BigDecimal amount = oldEnvelope.getRemainingAmount();
            Envelope nextEnvelope = envelopeRepository.findByBudgetPeriodIdAndCategoryId(
                    nextBudget.getId(), oldEnvelope.getCategory().getId()).orElseGet(() ->
                    envelopeRepository.save(new Envelope(nextBudget, oldEnvelope.getCategory(),
                            oldEnvelope.getName(), BigDecimal.ZERO, oldEnvelope.getWarningThreshold())));
            nextEnvelope.setAllocatedAmount(nextEnvelope.getAllocatedAmount().add(amount));
            nextEnvelope.setRemainingAmount(nextEnvelope.getRemainingAmount().add(amount));
            nextEnvelope.setFixedEnvelope(true);
            nextBudget.setTotalAllocated(nextBudget.getTotalAllocated().add(amount));
            oldEnvelope.setAllocatedAmount(oldEnvelope.getAllocatedAmount().subtract(amount));
            oldEnvelope.setRemainingAmount(BigDecimal.ZERO);
            previousBudget.setTotalAllocated(previousBudget.getTotalAllocated().subtract(amount));
            transferRepository.save(new EnvelopeTransfer(previousBudget, oldEnvelope, nextEnvelope, amount,
                    TransferReason.CARRY_FORWARD, "Khôi phục số dư phong bì cố định sang kỳ mới",
                    nextBudget.getWorkspace().getOwner()));
        }
    }

    @Transactional
    public BudgetPeriod updateDraftBudget(Long budgetId, BudgetRequest request) {
        requireEditorRole();
        BudgetPeriod budget = getBudget(budgetId);
        if (budget.getStatus() != BudgetStatus.DRAFT)
            throw new IllegalArgumentException("Chỉ có thể sửa kỳ ngân sách đang ở trạng thái nháp.");

        BigDecimal allocated = envelopeRepository.findByBudgetPeriodId(budgetId).stream()
                .map(Envelope::getAllocatedAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (request.totalIncome().compareTo(allocated) < 0)
            throw new IllegalArgumentException("Tiền khả dụng mới thấp hơn số đã phân bổ. Hãy xóa hoặc điều chỉnh phong bì trước.");
        validateAvailableFunds(request.totalIncome());

        budgetRepository.findByWorkspaceIdAndMonthAndYear(budget.getWorkspace().getId(), request.month(), request.year())
                .filter(existing -> !existing.getId().equals(budgetId))
                .ifPresent(existing -> { throw new IllegalArgumentException("Đã có kỳ ngân sách cho tháng/năm này."); });

        YearMonth month = YearMonth.of(request.year(), request.month());
        budget.setName(request.name().trim());
        budget.setMonth(month.getMonthValue());
        budget.setYear(month.getYear());
        budget.setStartDate(month.atDay(1));
        budget.setEndDate(month.atEndOfMonth());
        budget.setTotalIncome(request.totalIncome());
        budget.setTotalAllocated(allocated);
        budget.setRolloverPolicy(request.rolloverPolicy());
        return budget;
    }

    @Transactional
    public void deleteDraftBudget(Long budgetId) {
        requireEditorRole();
        BudgetPeriod budget = getBudget(budgetId);
        if (budget.getStatus() != BudgetStatus.DRAFT)
            throw new IllegalArgumentException("Chỉ có thể xóa kỳ ngân sách đang ở trạng thái nháp.");
        List<Envelope> envelopes = envelopeRepository.findByBudgetPeriodId(budgetId);
        boolean hasHistory = envelopes.stream().anyMatch(envelope ->
                transactionRepository.existsByEnvelopeId(envelope.getId())
                        || piggyBankEntryRepository.existsBySourceEnvelopeId(envelope.getId()));
        if (hasHistory || !transferRepository.findByBudgetPeriodId(budgetId).isEmpty())
            throw new IllegalArgumentException("Không thể xóa kỳ đã có giao dịch hoặc lịch sử điều chuyển.");
        envelopeRepository.deleteAll(envelopes);
        budgetRepository.delete(budget);
    }

    @Transactional
    public void confirmBudget(Long budgetId) {

        requireEditorRole();

        BudgetPeriod budget = getBudget(budgetId);

        if (budget.getStatus() != BudgetStatus.DRAFT) {

            throw new IllegalArgumentException(
                    "Chỉ có thể xác nhận kỳ ngân sách đang ở trạng thái nháp.");
        }

        BigDecimal allocated = envelopeRepository.findByBudgetPeriodId(budgetId).stream()
                .map(Envelope::getAllocatedAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        if (allocated.compareTo(budget.getTotalIncome()) != 0) {
            BigDecimal difference = budget.getTotalIncome().subtract(allocated).abs();
            String formattedDifference = java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(difference);
            if (allocated.compareTo(budget.getTotalIncome()) < 0) {
                throw new IllegalArgumentException("Còn thiếu " + formattedDifference
                        + " ₫ chưa phân bổ. Mở “Phong bì” của kỳ này, thêm hoặc chỉnh phân bổ rồi quay lại xác nhận.");
            }
            throw new IllegalArgumentException("Đã phân bổ vượt " + formattedDifference
                    + " ₫. Hãy xóa phong bì tạo nhầm hoặc sửa lại tiền khả dụng trước khi xác nhận.");
        }

        budget.setTotalAllocated(allocated);
        budget.setStatus(BudgetStatus.CONFIRMED);
    }

    private void requireEditorRole() {

        MemberRole role = workspaceContext
                .getCurrentUserRoleInWorkspace(workspaceContext.getCurrentWorkspaceId())
                .orElseThrow(() -> new AccessDeniedException(
                        "Bạn không có quyền sửa kỳ ngân sách này."));

        if (role == MemberRole.VIEWER) {

            throw new AccessDeniedException("Quyền xem không cho phép sửa kỳ ngân sách.");
        }
    }

    private void validateAvailableFunds(BigDecimal amount) {
        if (amount.stripTrailingZeros().scale() > 0)
            throw new IllegalArgumentException("Tiền khả dụng phải là số nguyên đồng Việt Nam.");
        Long workspaceId = workspaceContext.getCurrentWorkspaceId();
        BigDecimal accountFunds = accountRepository.findByWorkspaceId(workspaceId).stream()
                .map(Account::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal protectedSavings = piggyBankRepository.findByWorkspaceId(workspaceId)
                .map(PiggyBank::getTotalBalance).orElse(BigDecimal.ZERO);
        BigDecimal availableFunds = accountFunds.subtract(protectedSavings).max(BigDecimal.ZERO);
        if (amount.compareTo(availableFunds) > 0)
            throw new IllegalArgumentException("Ngân sách không thể vượt quá số dư khả dụng sau khi trừ tiền đã dành trong heo đất. Kỳ này bạn có thể phân bổ tối đa "
                    + formatVnd(availableFunds) + " ₫ (số dư tài khoản " + formatVnd(accountFunds)
                    + " ₫ trừ " + formatVnd(protectedSavings) + " ₫ đã dành trong heo đất).");
    }

    private String formatVnd(BigDecimal amount) {
        return java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("vi-VN")).format(amount);
    }
}
