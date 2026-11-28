package com.smartenvelope.service;

import com.smartenvelope.dto.savings.*;
import com.smartenvelope.entity.*;
import com.smartenvelope.enums.*;
import com.smartenvelope.exception.ResourceNotFoundException;
import com.smartenvelope.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Service xử lý nghiệp vụ mục tiêu tiết kiệm và tích lũy tiền vào heo đất điện
 * tử. Phụ trách bởi: Thành viên 4.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SavingsGoalService {

    private final SavingsGoalRepository goalRepository;
    private final PiggyBankRepository piggyBankRepository;
    private final PiggyBankEntryRepository entryRepository;
    private final WorkspaceContextService workspaceContext;
    private final EnvelopeRepository envelopeRepository;
    private final BudgetPeriodRepository budgetRepository;
    private final AccountRepository accountRepository;
    private final CurrentUserService currentUserService;
    private final UserFinanceSettingsRepository settingsRepository;
    private final MonthCloseRepository monthCloseRepository;
    private final EnvelopeTransferRepository transferRepository;

    public List<SavingsGoalResponse> getGoals() {

        return goalRepository.findByWorkspaceId(workspaceContext.getCurrentWorkspaceId()).stream()
                .map(SavingsGoalResponse::new).toList();
    }

    public SavingsGoalResponse getGoal(Long goalId) {
        return new SavingsGoalResponse(getGoalInCurrentWorkspace(goalId));
    }

    public List<SavingsGoalHistoryItem> getGoalHistory(Long goalId) {
        getGoalInCurrentWorkspace(goalId);
        return entryRepository.findBySavingsGoalIdOrderByCreatedAtDescIdDesc(goalId).stream()
                .map(SavingsGoalHistoryItem::new).toList();
    }

    public BigDecimal getPiggyBankBalance() {

        return piggyBankRepository.findByWorkspaceId(workspaceContext.getCurrentWorkspaceId())
                .map(PiggyBank::getTotalBalance).orElse(BigDecimal.ZERO);
    }

    public List<Envelope> getDepositSources() {
        Long workspaceId = workspaceContext.getCurrentWorkspaceId();
        return budgetRepository.findByWorkspaceIdOrderByYearDescMonthDesc(workspaceId).stream()
                .filter(budget -> budget.getStatus() == BudgetStatus.CONFIRMED)
                .flatMap(budget -> envelopeRepository.findByBudgetPeriodId(budget.getId()).stream())
                .filter(envelope -> !Boolean.TRUE.equals(envelope.getFixedEnvelope()))
                .filter(envelope -> envelope.getRemainingAmount().signum() > 0)
                .toList();
    }

    public List<Envelope> getWithdrawalDestinations() {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        return budgetRepository.findByWorkspaceIdAndMonthAndYear(workspaceContext.getCurrentWorkspaceId(),
                        today.getMonthValue(), today.getYear())
                .filter(budget -> budget.getStatus() == BudgetStatus.CONFIRMED)
                .map(budget -> envelopeRepository.findByBudgetPeriodId(budget.getId()))
                .orElseGet(List::of);
    }

    public SurplusInfo getPreviousMonthSurplusInfo() {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        YearMonth previousMonth = YearMonth.from(today).minusMonths(1);
        Long workspaceId = workspaceContext.getCurrentWorkspaceId();
        int salaryDay = settingsRepository.findByUserId(currentUserService.getCurrentUserId())
                .map(UserFinanceSettings::getSalaryDay).orElse(5);
        LocalDate payday = today.withDayOfMonth(Math.min(salaryDay, today.lengthOfMonth()));
        String monthLabel = previousMonth.format(DateTimeFormatter.ofPattern("MM/yyyy"));

        BudgetPeriod budget = budgetRepository.findByWorkspaceIdAndMonthAndYear(workspaceId,
                previousMonth.getMonthValue(), previousMonth.getYear()).orElse(null);
        if (budget == null) {
            return new SurplusInfo(false, monthLabel, BigDecimal.ZERO,
                    "Chưa có ngân sách tháng trước để chuyển số dư.");
        }
        if (budget.getStatus() == BudgetStatus.CLOSED) {
            return new SurplusInfo(false, monthLabel, BigDecimal.ZERO,
                    "Ngân sách tháng trước đã được chốt.");
        }
        if (budget.getStatus() != BudgetStatus.CONFIRMED
                || budget.getRolloverPolicy() != RolloverPolicy.SWEEP_TO_PIGGY) {
            return new SurplusInfo(false, monthLabel, BigDecimal.ZERO,
                    "Ngân sách tháng trước chưa xác nhận hoặc không đặt chuyển tiền dư vào tiết kiệm.");
        }

        BigDecimal remaining = envelopeRepository.findByBudgetPeriodId(budget.getId()).stream()
                .filter(envelope -> !Boolean.TRUE.equals(envelope.getFixedEnvelope()))
                .map(Envelope::getRemainingAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (remaining.signum() <= 0) {
            return new SurplusInfo(false, monthLabel, BigDecimal.ZERO,
                    "Ngân sách tháng trước không còn tiền dư để chuyển.");
        }
        if (today.isBefore(payday)) {
            return new SurplusInfo(false, monthLabel, remaining,
                    "Có thể chuyển tiền dư từ ngày nhận lương "
                            + payday.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) + ".");
        }
        return new SurplusInfo(true, monthLabel, remaining,
                "Tiền dư sẽ được chuyển vào mục tiêu bạn chọn.");
    }

    @Transactional
    public SavingsGoal createGoal(SavingsGoalRequest request) {

        requireEditorRole();

        BigDecimal initialAmount = request.initialAmount() == null ? BigDecimal.ZERO
                : request.initialAmount();
        requireWholeVnd(initialAmount);
        requireWholeVnd(request.targetAmount());

        if (initialAmount.compareTo(request.targetAmount()) > 0) {

            throw new IllegalArgumentException("Số tiền ban đầu không được lớn hơn mục tiêu.");
        }

        requireAvailableFunds(initialAmount);

        Workspace workspace = workspaceContext.getCurrentWorkspace();

        SavingsGoal goal = new SavingsGoal(workspace, request.name().trim(), request.targetAmount(),
                request.targetDate());

        goal.setCurrentAmount(initialAmount);

        if (initialAmount.compareTo(request.targetAmount()) == 0) {

            goal.setStatus(SavingsGoalStatus.COMPLETED);
        }

        goal = goalRepository.save(goal);

        if (initialAmount.signum() > 0) {
            transferToPiggyBank(workspace, initialAmount, goal, null,
                    PiggyBankEntryType.MANUAL_DEPOSIT,
                    "Nạp thủ công cho mục tiêu: " + goal.getName());
        }

        return goal;
    }

    @Transactional
    public void deposit(Long goalId, BigDecimal amount, Long sourceEnvelopeId) {

        requireEditorRole();

        SavingsGoal goal = getGoalInCurrentWorkspace(goalId);

        if (amount == null || amount.signum() <= 0) {

            throw new IllegalArgumentException("Số tiền nạp phải lớn hơn 0.");
        }
        requireWholeVnd(amount);

        if (goal.getStatus() != SavingsGoalStatus.ACTIVE) {

            throw new IllegalArgumentException("Chỉ có thể nạp vào mục tiêu đang hoạt động.");
        }

        if (sourceEnvelopeId == null)
            throw new IllegalArgumentException("Hãy chọn phong bì nguồn cho khoản nạp.");

        Long workspaceId = workspaceContext.getCurrentWorkspaceId();
        Envelope source = envelopeRepository.findById(sourceEnvelopeId)
                .filter(envelope -> envelope.getBudgetPeriod().getWorkspace().getId().equals(workspaceId))
                .filter(envelope -> envelope.getBudgetPeriod().getStatus() == BudgetStatus.CONFIRMED)
                .orElseThrow(() -> new IllegalArgumentException("Phong bì nguồn không hợp lệ hoặc kỳ đã đóng."));
        if (Boolean.TRUE.equals(source.getFixedEnvelope()))
            throw new IllegalArgumentException("Phong bì cố định được bảo vệ, không thể trích tiền nạp vào heo đất.");
        if (source.getRemainingAmount().compareTo(amount) < 0)
            throw new IllegalArgumentException("Phong bì nguồn không đủ số dư để nạp.");

        BigDecimal newAmount = goal.getCurrentAmount().add(amount);

        if (newAmount.compareTo(goal.getTargetAmount()) > 0) {

            throw new IllegalArgumentException(
                    "Số tiền nạp vượt quá số tiền còn thiếu của mục tiêu.");
        }

        goal.setCurrentAmount(newAmount);

        if (newAmount.compareTo(goal.getTargetAmount()) == 0) {

            goal.setStatus(SavingsGoalStatus.COMPLETED);
        }

        source.setAllocatedAmount(source.getAllocatedAmount().subtract(amount));
        source.setRemainingAmount(source.getRemainingAmount().subtract(amount));
        BudgetPeriod sourceBudget = source.getBudgetPeriod();
        sourceBudget.setTotalAllocated(sourceBudget.getTotalAllocated().subtract(amount));
        sourceBudget.setTotalIncome(sourceBudget.getTotalIncome().subtract(amount));

        transferToPiggyBank(goal.getWorkspace(), amount, goal, source,
                PiggyBankEntryType.MANUAL_DEPOSIT,
                "Nạp từ phong bì " + source.getName() + " cho mục tiêu: " + goal.getName());
    }

    @Transactional
    public void withdraw(Long goalId, BigDecimal amount, Long destinationEnvelopeId) {
        requireEditorRole();
        SavingsGoal goal = getGoalInCurrentWorkspace(goalId);
        if (amount == null || amount.signum() <= 0) throw new IllegalArgumentException("Số tiền rút phải lớn hơn 0.");
        requireWholeVnd(amount);
        if (goal.getCurrentAmount().compareTo(amount) < 0) throw new IllegalArgumentException("Mục tiêu không đủ số dư để rút.");
        if (destinationEnvelopeId == null)
            throw new IllegalArgumentException("Hãy chọn phong bì nhận tiền rút.");
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        Long workspaceId = workspaceContext.getCurrentWorkspaceId();
        Envelope destination = envelopeRepository.findById(destinationEnvelopeId)
                .filter(envelope -> envelope.getBudgetPeriod().getWorkspace().getId().equals(workspaceId))
                .filter(envelope -> envelope.getBudgetPeriod().getStatus() == BudgetStatus.CONFIRMED)
                .filter(envelope -> envelope.getBudgetPeriod().getMonth() == today.getMonthValue()
                        && envelope.getBudgetPeriod().getYear() == today.getYear())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Phong bì nhận phải thuộc kỳ ngân sách tháng hiện tại đã xác nhận."));
        PiggyBank bank = piggyBankRepository.findByWorkspaceId(goal.getWorkspace().getId())
                .orElseThrow(() -> new IllegalArgumentException("Heo đất chưa có số dư."));
        if (bank.getTotalBalance().compareTo(amount) < 0) throw new IllegalArgumentException("Số dư heo đất không đủ để rút.");
        bank.setTotalBalance(bank.getTotalBalance().subtract(amount));
        goal.setCurrentAmount(goal.getCurrentAmount().subtract(amount));
        if (goal.getStatus() == SavingsGoalStatus.COMPLETED) goal.setStatus(SavingsGoalStatus.ACTIVE);
        destination.setAllocatedAmount(destination.getAllocatedAmount().add(amount));
        destination.setRemainingAmount(destination.getRemainingAmount().add(amount));
        BudgetPeriod destinationBudget = destination.getBudgetPeriod();
        destinationBudget.setTotalIncome(destinationBudget.getTotalIncome().add(amount));
        destinationBudget.setTotalAllocated(destinationBudget.getTotalAllocated().add(amount));
        PiggyBankEntry entry = new PiggyBankEntry(bank, amount, PiggyBankEntryType.WITHDRAW, null, goal,
                "Rút từ mục tiêu " + goal.getName() + " về phong bì " + destination.getName());
        entry.setDestinationEnvelope(destination);
        entryRepository.save(entry);
    }

    @Transactional
    public BigDecimal sweepPreviousMonthSurplus(Long goalId) {
        requireEditorRole();
        SavingsGoal goal = getGoalInCurrentWorkspace(goalId);
        if (goal.getStatus() != SavingsGoalStatus.ACTIVE)
            throw new IllegalArgumentException(
                    "Chỉ có thể nhận tiền dư vào mục tiêu đang hoạt động.");

        SurplusInfo surplusInfo = getPreviousMonthSurplusInfo();
        if (!surplusInfo.eligible())
            throw new IllegalArgumentException(surplusInfo.message());
        BigDecimal goalRoom = goal.getTargetAmount().subtract(goal.getCurrentAmount());
        if (goalRoom.signum() <= 0)
            throw new IllegalArgumentException("Mục tiêu này đã đạt số tiền cần thiết.");

        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        YearMonth previousMonth = YearMonth.from(today).minusMonths(1);
        BudgetPeriod budget = budgetRepository
                .findByWorkspaceIdAndMonthAndYear(workspaceContext.getCurrentWorkspaceId(),
                        previousMonth.getMonthValue(), previousMonth.getYear())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Không tìm thấy ngân sách tháng trước."));
        BigDecimal transferAmount = surplusInfo.amount().min(goalRoom);
        BigDecimal leftToTransfer = transferAmount;
        Workspace workspace = goal.getWorkspace();
        PiggyBank bank = piggyBankRepository.findByWorkspaceId(workspace.getId()).orElseGet(
                () -> piggyBankRepository.save(new PiggyBank(workspace, BigDecimal.ZERO)));

        for (Envelope envelope : envelopeRepository.findByBudgetPeriodId(budget.getId())) {
            if (leftToTransfer.signum() == 0)
                break;
            if (Boolean.TRUE.equals(envelope.getFixedEnvelope())) continue;
            BigDecimal amount = envelope.getRemainingAmount().min(leftToTransfer);
            if (amount.signum() <= 0)
                continue;
            envelope.setAllocatedAmount(envelope.getAllocatedAmount().subtract(amount));
            envelope.setRemainingAmount(envelope.getRemainingAmount().subtract(amount));
            budget.setTotalAllocated(budget.getTotalAllocated().subtract(amount));
            bank.setTotalBalance(bank.getTotalBalance().add(amount));
            entryRepository.save(new PiggyBankEntry(bank, amount, PiggyBankEntryType.SWEEP,
                    envelope, goal, "Chuyển tiền dư tháng " + surplusInfo.monthLabel()
                            + " vào mục tiêu: " + goal.getName()));
            leftToTransfer = leftToTransfer.subtract(amount);
        }

        goal.setCurrentAmount(goal.getCurrentAmount().add(transferAmount));
        if (goal.getCurrentAmount().compareTo(goal.getTargetAmount()) >= 0)
            goal.setStatus(SavingsGoalStatus.COMPLETED);

        BigDecimal remainder = surplusInfo.amount().subtract(transferAmount);
        if (remainder.signum() == 0) {
            BigDecimal spent = envelopeRepository.findByBudgetPeriodId(budget.getId()).stream()
                    .map(Envelope::getSpentAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            MonthClose close = monthCloseRepository.findByBudgetPeriodId(budget.getId())
                    .orElseGet(() -> new MonthClose(budget, currentUserService.getCurrentUser(), spent,
                            BigDecimal.ZERO, "Chuyển toàn bộ tiền dư khả dụng vào mục tiêu tiết kiệm."));
            close.setTotalSaved(close.getTotalSaved().add(transferAmount));
            monthCloseRepository.save(close);
            budget.setStatus(BudgetStatus.CLOSED);
        }
        return transferAmount;
    }

    /** Quét số dư phong bì không bị khóa vào heo đất sau khi kỳ đã kết thúc. */
    @Transactional
    public void closeExpiredPeriods() {

        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

        // Duyệt mọi kỳ ngân sách trong database
        for (BudgetPeriod budget : budgetRepository.findAll()) {

            // Muốn được xử lý thì:
            // Đang ở trạng thái CONFIRMED.
            // endDate trước hôm nay; kỳ kết thúc đúng hôm nay chưa được chốt.
            // Chính sách tiền dư là SWEEP_TO_PIGGY.
            // Chưa có bản ghi MonthClose cho kỳ này, nhằm tránh chốt lặp.
            if (budget.getStatus() != BudgetStatus.CONFIRMED || !budget.getEndDate().isBefore(today)
                    || monthCloseRepository.existsByBudgetPeriodId(budget.getId()))
                continue;

            List<Envelope> envelopes = envelopeRepository.findByBudgetPeriodId(budget.getId());

            // Biến để cộng tổng tiền được gom
            BigDecimal swept = BigDecimal.ZERO;

            if (budget.getRolloverPolicy() == RolloverPolicy.CARRY_FORWARD) {
                YearMonth nextMonth = YearMonth.of(budget.getYear(), budget.getMonth()).plusMonths(1);
                BudgetPeriod nextBudget = budgetRepository.findByWorkspaceIdAndMonthAndYear(
                        budget.getWorkspace().getId(), nextMonth.getMonthValue(), nextMonth.getYear()).orElseGet(() ->
                        budgetRepository.save(new BudgetPeriod(budget.getWorkspace(), "Ngân sách tháng " + nextMonth.getMonthValue(),
                                nextMonth.getMonthValue(), nextMonth.getYear(), nextMonth.atDay(1), nextMonth.atEndOfMonth(), BigDecimal.ZERO)));
                if (nextBudget.getStatus() == BudgetStatus.CLOSED)
                    throw new IllegalStateException("Không thể chuyển số dư vào kỳ tiếp theo vì kỳ đó đã chốt.");
                {
                    for (Envelope oldEnvelope : envelopes) {
                        BigDecimal amount = oldEnvelope.getRemainingAmount().max(BigDecimal.ZERO);
                        if (amount.signum() == 0) continue;
                        carryEnvelopeToNextPeriod(budget, nextBudget, oldEnvelope, amount);
                        swept = swept.add(amount);
                    }
                }
                BigDecimal spent = envelopes.stream().map(Envelope::getSpentAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
                monthCloseRepository.save(new MonthClose(budget, budget.getWorkspace().getOwner(), spent, swept,
                        "Tự động chuyển số dư phong bì sang kỳ tiếp theo."));
                budget.setStatus(BudgetStatus.CLOSED);
                continue;
            }

            if (budget.getRolloverPolicy() != RolloverPolicy.SWEEP_TO_PIGGY) continue;

            for (Envelope envelope : envelopes) {

                BigDecimal amount = envelope.getRemainingAmount().max(BigDecimal.ZERO);

                // signum() == 0 nghĩa là không có tiền để gom, nên bỏ qua phong
                // bì đó.
                if (amount.signum() == 0)
                    continue;

                if (Boolean.TRUE.equals(envelope.getFixedEnvelope())) {
                    YearMonth nextMonth = YearMonth.of(budget.getYear(), budget.getMonth()).plusMonths(1);
                    BudgetPeriod nextBudget = budgetRepository.findByWorkspaceIdAndMonthAndYear(
                            budget.getWorkspace().getId(), nextMonth.getMonthValue(), nextMonth.getYear())
                            .orElseGet(() -> budgetRepository.save(new BudgetPeriod(budget.getWorkspace(),
                                    "Ngân sách tháng " + nextMonth.getMonthValue(), nextMonth.getMonthValue(),
                                    nextMonth.getYear(), nextMonth.atDay(1), nextMonth.atEndOfMonth(), BigDecimal.ZERO)));
                    if (nextBudget.getStatus() == BudgetStatus.CLOSED)
                        throw new IllegalStateException("Không thể chuyển phong bì cố định vì kỳ tiếp theo đã đóng.");
                    carryEnvelopeToNextPeriod(budget, nextBudget, envelope, amount);
                    continue;
                }

                // Ba dòng này loại phần tiền dư khỏi ngân sách chi tiêu
                // Giảm số tiền đã phân bổ của phong bì đi amount
                // Đặt số dư phong bì về 0
                // Giảm tổng tiền đã phân bổ của cả kỳ đi đúng amount
                envelope.setAllocatedAmount(envelope.getAllocatedAmount().subtract(amount));
                envelope.setRemainingAmount(BigDecimal.ZERO);
                budget.setTotalAllocated(budget.getTotalAllocated().subtract(amount));

                transferToPiggyBank(budget.getWorkspace(), amount, null, envelope,
                        PiggyBankEntryType.SWEEP,
                        "Tự động gom tiền dư cuối kỳ: " + budget.getName());

                // Cộng số tiền vừa chuyển
                swept = swept.add(amount);
            }

            // Ghi tổng kết và đóng kỳ
            // Dòng này cộng spentAmount của tất cả phong bì trong kỳ để ra tổng
            // đã chi, kể cả các phong bì không có tiền dư để gom.
            BigDecimal spent = envelopes.stream().map(Envelope::getSpentAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            // Lưu kỳ được chốt
            monthCloseRepository
                    .save(new MonthClose(budget, budget.getWorkspace().getOwner(), spent, swept,
                            "Tự động chuyển số dư phong bì chưa khóa vào Lợn đất; phong bì cố định được chuyển sang kỳ sau."));

            budget.setStatus(BudgetStatus.CLOSED);
        }
    }

    private void carryEnvelopeToNextPeriod(BudgetPeriod oldBudget, BudgetPeriod nextBudget,
            Envelope oldEnvelope, BigDecimal amount) {
        Envelope nextEnvelope = envelopeRepository.findByBudgetPeriodIdAndCategoryId(
                nextBudget.getId(), oldEnvelope.getCategory().getId()).orElseGet(() ->
                envelopeRepository.save(new Envelope(nextBudget, oldEnvelope.getCategory(),
                        oldEnvelope.getName(), BigDecimal.ZERO, oldEnvelope.getWarningThreshold())));
        if (Boolean.TRUE.equals(oldEnvelope.getFixedEnvelope())) nextEnvelope.setFixedEnvelope(true);
        nextEnvelope.setAllocatedAmount(nextEnvelope.getAllocatedAmount().add(amount));
        nextEnvelope.setRemainingAmount(nextEnvelope.getRemainingAmount().add(amount));
        nextBudget.setTotalIncome(nextBudget.getTotalIncome().add(amount));
        nextBudget.setTotalAllocated(nextBudget.getTotalAllocated().add(amount));
        oldEnvelope.setAllocatedAmount(oldEnvelope.getAllocatedAmount().subtract(amount));
        oldEnvelope.setRemainingAmount(oldEnvelope.getRemainingAmount().subtract(amount));
        oldBudget.setTotalAllocated(oldBudget.getTotalAllocated().subtract(amount));
        transferRepository.save(new EnvelopeTransfer(oldBudget, oldEnvelope, nextEnvelope, amount,
                TransferReason.CARRY_FORWARD, "Chuyển phong bì cố định/số dư sang kỳ tiếp theo",
                oldBudget.getWorkspace().getOwner()));
    }

    private void requireAvailableFunds(BigDecimal amount) {
        BigDecimal accountBalance = accountRepository
                .findByWorkspaceId(workspaceContext.getCurrentWorkspaceId()).stream()
                .map(Account::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal alreadySaved = piggyBankRepository
                .findByWorkspaceId(workspaceContext.getCurrentWorkspaceId())
                .map(PiggyBank::getTotalBalance).orElse(BigDecimal.ZERO);
        if (amount.compareTo(accountBalance.subtract(alreadySaved).max(BigDecimal.ZERO)) > 0)
            throw new IllegalArgumentException(
                    "Số dư tài khoản khả dụng không đủ để nạp khoản tiết kiệm này.");
    }

    private void requireWholeVnd(BigDecimal amount) {
        if (amount.stripTrailingZeros().scale() > 0)
            throw new IllegalArgumentException("Số tiền phải là số nguyên đồng Việt Nam.");
    }

    private SavingsGoal getGoalInCurrentWorkspace(Long goalId) {

        Long workspaceId = workspaceContext.getCurrentWorkspaceId();

        return goalRepository.findById(goalId)
                .filter(goal -> goal.getWorkspace().getId().equals(workspaceId)).orElseThrow(
                        () -> new ResourceNotFoundException("Không tìm thấy mục tiêu tiết kiệm."));
    }

    private void requireEditorRole() {

        MemberRole role = workspaceContext
                .getCurrentUserRoleInWorkspace(workspaceContext.getCurrentWorkspaceId())
                .orElseThrow(() -> new AccessDeniedException(
                        "Bạn không có quyền sửa dữ liệu tiết kiệm."));

        if (role == MemberRole.VIEWER) {

            throw new AccessDeniedException("Quyền xem không cho phép sửa dữ liệu tiết kiệm.");
        }
    }

    // Tăng số dư heo đất của một workspace và ghi một dòng lịch sử giải thích
    // khoản tăng đó
    private void transferToPiggyBank(Workspace workspace, BigDecimal amount, SavingsGoal goal,
            Envelope source, PiggyBankEntryType type, String note) {

        // Code tìm heo đất theo ID của workspace. Nếu đã có, dùng heo đất đó.
        // Nếu chưa có thì tạo
        PiggyBank bank = piggyBankRepository.findByWorkspaceId(workspace.getId()).orElseGet(
                () -> piggyBankRepository.save(new PiggyBank(workspace, BigDecimal.ZERO)));

        bank.setTotalBalance(bank.getTotalBalance().add(amount));

        entryRepository.save(new PiggyBankEntry(bank, amount, type, source, goal, note));
    }

    public record SurplusInfo(
            boolean eligible,
            String monthLabel,
            BigDecimal amount,
            String message) {
    }
}
