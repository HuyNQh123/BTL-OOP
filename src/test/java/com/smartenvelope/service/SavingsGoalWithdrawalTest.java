package com.smartenvelope.service;

import com.smartenvelope.entity.*;
import com.smartenvelope.enums.BudgetStatus;
import com.smartenvelope.enums.MemberRole;
import com.smartenvelope.enums.PiggyBankEntryType;
import com.smartenvelope.enums.SavingsGoalStatus;
import com.smartenvelope.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SavingsGoalWithdrawalTest {

    @Mock private SavingsGoalRepository goalRepository;
    @Mock private PiggyBankRepository piggyBankRepository;
    @Mock private PiggyBankEntryRepository entryRepository;
    @Mock private WorkspaceContextService workspaceContext;
    @Mock private EnvelopeRepository envelopeRepository;
    @Mock private BudgetPeriodRepository budgetRepository;
    @Mock private AccountRepository accountRepository;
    @Mock private CurrentUserService currentUserService;
    @Mock private UserFinanceSettingsRepository settingsRepository;
    @Mock private MonthCloseRepository monthCloseRepository;
    @Mock private EnvelopeTransferRepository transferRepository;

    @InjectMocks private SavingsGoalService service;

    private Workspace workspace;
    private SavingsGoal goal;
    private PiggyBank bank;
    private BudgetPeriod budget;
    private Envelope envelope;

    @BeforeEach
    void setUp() {
        workspace = new Workspace();
        workspace.setId(1L);
        goal = new SavingsGoal(workspace, "Mua điện thoại", new BigDecimal("1000000"), null);
        goal.setId(3L);
        goal.setCurrentAmount(new BigDecimal("1000000"));
        goal.setStatus(SavingsGoalStatus.COMPLETED);
        bank = new PiggyBank(workspace, new BigDecimal("1000000"));

        YearMonth month = YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        budget = new BudgetPeriod(workspace, "Ngân sách tháng này", month.getMonthValue(), month.getYear(),
                month.atDay(1), month.atEndOfMonth(), new BigDecimal("2000000"));
        budget.setId(5L);
        budget.setStatus(BudgetStatus.CONFIRMED);
        budget.setTotalAllocated(new BigDecimal("2000000"));
        Category category = new Category();
        category.setId(6L);
        category.setName("Ăn uống");
        envelope = new Envelope(budget, category, "Ăn uống", new BigDecimal("300000"), 80);
        envelope.setId(7L);
    }

    private void allowWithdrawal() {
        when(workspaceContext.getCurrentWorkspaceId()).thenReturn(1L);
        when(workspaceContext.getCurrentUserRoleInWorkspace(1L)).thenReturn(Optional.of(MemberRole.OWNER));
        when(goalRepository.findById(3L)).thenReturn(Optional.of(goal));
        when(envelopeRepository.findById(7L)).thenReturn(Optional.of(envelope));
    }

    @Test
    void withdrawCompletedGoalIntoLockedEnvelopeKeepsAccountBalanceUntouched() {
        envelope.setFixedEnvelope(true);
        allowWithdrawal();
        when(piggyBankRepository.findByWorkspaceId(1L)).thenReturn(Optional.of(bank));

        service.withdraw(3L, new BigDecimal("200000"), 7L);

        assertEquals(new BigDecimal("800000"), goal.getCurrentAmount());
        assertEquals(SavingsGoalStatus.ACTIVE, goal.getStatus());
        assertEquals(new BigDecimal("800000"), bank.getTotalBalance());
        assertEquals(new BigDecimal("500000"), envelope.getAllocatedAmount());
        assertEquals(new BigDecimal("500000"), envelope.getRemainingAmount());
        assertEquals(new BigDecimal("2200000"), budget.getTotalIncome());
        assertEquals(new BigDecimal("2200000"), budget.getTotalAllocated());
        verifyNoInteractions(accountRepository);

        ArgumentCaptor<PiggyBankEntry> saved = ArgumentCaptor.forClass(PiggyBankEntry.class);
        verify(entryRepository).save(saved.capture());
        assertEquals(PiggyBankEntryType.WITHDRAW, saved.getValue().getType());
        assertSame(envelope, saved.getValue().getDestinationEnvelope());
        assertNull(saved.getValue().getSourceEnvelope());
    }

    @Test
    void activeGoalStaysActiveAndLockedEnvelopeIsOfferedAsDestination() {
        goal.setCurrentAmount(new BigDecimal("400000"));
        goal.setStatus(SavingsGoalStatus.ACTIVE);
        envelope.setFixedEnvelope(true);
        when(workspaceContext.getCurrentWorkspaceId()).thenReturn(1L);
        when(budgetRepository.findByWorkspaceIdAndMonthAndYear(1L, budget.getMonth(), budget.getYear()))
                .thenReturn(Optional.of(budget));
        when(envelopeRepository.findByBudgetPeriodId(5L)).thenReturn(List.of(envelope));
        assertEquals(List.of(envelope), service.getWithdrawalDestinations());

        allowWithdrawal();
        when(piggyBankRepository.findByWorkspaceId(1L)).thenReturn(Optional.of(bank));
        service.withdraw(3L, new BigDecimal("200000"), 7L);
        assertEquals(new BigDecimal("200000"), goal.getCurrentAmount());
        assertEquals(SavingsGoalStatus.ACTIVE, goal.getStatus());
    }

    @Test
    void rejectsEnvelopeFromAnotherWorkspaceWithoutChangingMoney() {
        Workspace other = new Workspace();
        other.setId(2L);
        budget.setWorkspace(other);
        allowWithdrawal();

        assertThrows(IllegalArgumentException.class,
                () -> service.withdraw(3L, new BigDecimal("200000"), 7L));
        assertEquals(new BigDecimal("1000000"), goal.getCurrentAmount());
        assertEquals(new BigDecimal("1000000"), bank.getTotalBalance());
        verify(entryRepository, never()).save(any());
    }

    @Test
    void rejectsClosedOrOlderBudgetWithoutChangingMoney() {
        allowWithdrawal();
        budget.setStatus(BudgetStatus.CLOSED);
        assertThrows(IllegalArgumentException.class,
                () -> service.withdraw(3L, new BigDecimal("200000"), 7L));

        budget.setStatus(BudgetStatus.CONFIRMED);
        YearMonth previous = YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh")).minusMonths(1);
        budget.setMonth(previous.getMonthValue());
        budget.setYear(previous.getYear());
        assertThrows(IllegalArgumentException.class,
                () -> service.withdraw(3L, new BigDecimal("200000"), 7L));
        assertEquals(new BigDecimal("300000"), envelope.getRemainingAmount());
        verify(entryRepository, never()).save(any());
    }

    @Test
    void rejectsAmountGreaterThanGoalOrPiggyBalance() {
        when(workspaceContext.getCurrentWorkspaceId()).thenReturn(1L);
        when(workspaceContext.getCurrentUserRoleInWorkspace(1L)).thenReturn(Optional.of(MemberRole.OWNER));
        when(goalRepository.findById(3L)).thenReturn(Optional.of(goal));
        assertThrows(IllegalArgumentException.class,
                () -> service.withdraw(3L, new BigDecimal("1000001"), 7L));

        when(envelopeRepository.findById(7L)).thenReturn(Optional.of(envelope));
        bank.setTotalBalance(new BigDecimal("100000"));
        when(piggyBankRepository.findByWorkspaceId(1L)).thenReturn(Optional.of(bank));
        assertThrows(IllegalArgumentException.class,
                () -> service.withdraw(3L, new BigDecimal("200000"), 7L));
        verify(entryRepository, never()).save(any());
    }

    @Test
    void historyIncludesSourceAndDestinationWithoutMixingGoals() {
        when(workspaceContext.getCurrentWorkspaceId()).thenReturn(1L);
        when(goalRepository.findById(3L)).thenReturn(Optional.of(goal));
        PiggyBankEntry deposit = new PiggyBankEntry(bank, new BigDecimal("100000"),
                PiggyBankEntryType.MANUAL_DEPOSIT, envelope, goal, "Nạp tiền");
        PiggyBankEntry withdrawal = new PiggyBankEntry(bank, new BigDecimal("200000"),
                PiggyBankEntryType.WITHDRAW, null, goal, "Rút tiền");
        withdrawal.setDestinationEnvelope(envelope);
        when(entryRepository.findBySavingsGoalIdOrderByCreatedAtDescIdDesc(3L))
                .thenReturn(List.of(withdrawal, deposit));

        var history = service.getGoalHistory(3L);

        assertEquals(2, history.size());
        assertEquals("Phong bì nhận: Ăn uống", history.get(0).envelope());
        assertTrue(history.get(0).withdrawal());
        assertEquals("Phong bì nguồn: Ăn uống", history.get(1).envelope());
        assertFalse(history.get(1).withdrawal());
    }
}
