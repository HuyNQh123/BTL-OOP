package com.smartenvelope.service;

import com.smartenvelope.dto.account.AccountRequest;
import com.smartenvelope.dto.account.AccountResponse;
import com.smartenvelope.entity.Account;
import com.smartenvelope.repository.AccountRepository;
import com.smartenvelope.repository.AccountTransferRepository;
import com.smartenvelope.repository.TransactionRepository;
import com.smartenvelope.repository.AccountReconciliationRepository;
import com.smartenvelope.repository.PiggyBankRepository;
import com.smartenvelope.dto.account.AccountTransferRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccountService {
    private final AccountRepository accountRepository;
    private final WorkspaceContextService workspaceContext;
    private final AccountTransferRepository transferRepository;
    private final CurrentUserService currentUserService;
    private final TransactionRepository transactionRepository;
    private final AccountReconciliationRepository reconciliationRepository;
    private final PiggyBankRepository piggyBankRepository;

    public List<AccountResponse> getCurrentWorkspaceAccounts() {
        return accountRepository.findByWorkspaceId(workspaceContext.getCurrentWorkspaceId())
                .stream().map(AccountResponse::new).toList();
    }

    public BalanceSummary getBalanceSummary() {
        Long workspaceId = workspaceContext.getCurrentWorkspaceId();
        BigDecimal accountBalance = accountRepository.findByWorkspaceId(workspaceId).stream()
                .filter(account -> Boolean.TRUE.equals(account.getActive()))
                .map(Account::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal reservedInPiggyBank = piggyBankRepository.findByWorkspaceId(workspaceId)
                .map(com.smartenvelope.entity.PiggyBank::getTotalBalance).orElse(BigDecimal.ZERO);
        return new BalanceSummary(accountBalance, reservedInPiggyBank,
                accountBalance.subtract(reservedInPiggyBank));
    }

    public record BalanceSummary(BigDecimal accountBalance, BigDecimal reservedInPiggyBank,
            BigDecimal availableBalance) { }

    public List<com.smartenvelope.entity.AccountTransfer> getRecentTransfers() {
        return transferRepository.findTop100ByWorkspaceIdOrderByCreatedAtDesc(workspaceContext.getCurrentWorkspaceId());
    }

    public List<com.smartenvelope.entity.AccountReconciliation> getRecentReconciliations() {
        return reconciliationRepository.findTop100ByWorkspaceIdOrderByCreatedAtDesc(workspaceContext.getCurrentWorkspaceId());
    }

    @Transactional
    public void reconcile(Long accountId, java.math.BigDecimal actualBalance, String note) {
        requireEditorRole();
        if (actualBalance == null || actualBalance.signum() < 0 || actualBalance.stripTrailingZeros().scale() > 0)
            throw new IllegalArgumentException("Số dư thực tế phải là số nguyên VND không âm.");
        if (note != null && note.length() > 255) throw new IllegalArgumentException("Ghi chú tối đa 255 ký tự.");
        Account account = getAccount(accountId);
        if (!Boolean.TRUE.equals(account.getActive())) throw new IllegalArgumentException("Không thể đối chiếu tài khoản đã lưu trữ.");
        java.math.BigDecimal previous = account.getBalance();
        account.setBalance(actualBalance);
        reconciliationRepository.save(new com.smartenvelope.entity.AccountReconciliation(
                account.getWorkspace(), account, currentUserService.getCurrentUser(), previous, actualBalance,
                note == null || note.isBlank() ? null : note.trim()));
    }

    @Transactional
    public void transfer(AccountTransferRequest request) {
        requireEditorRole();
        if (request.amount().stripTrailingZeros().scale() > 0) throw new IllegalArgumentException("Số tiền phải là số nguyên đồng Việt Nam.");
        Long workspaceId = workspaceContext.getCurrentWorkspaceId();
        Account from = accountRepository.findById(request.fromAccountId()).filter(a -> a.getWorkspace().getId().equals(workspaceId) && Boolean.TRUE.equals(a.getActive()))
                .orElseThrow(() -> new IllegalArgumentException("Tài khoản nguồn không hợp lệ."));
        Account to = accountRepository.findById(request.toAccountId()).filter(a -> a.getWorkspace().getId().equals(workspaceId) && Boolean.TRUE.equals(a.getActive()))
                .orElseThrow(() -> new IllegalArgumentException("Tài khoản nhận không hợp lệ."));
        if (from.getId().equals(to.getId())) throw new IllegalArgumentException("Tài khoản nguồn và nhận phải khác nhau.");
        if (from.getType() == com.smartenvelope.enums.AccountType.CREDIT || to.getType() == com.smartenvelope.enums.AccountType.CREDIT)
            throw new IllegalArgumentException("Chuyển khoản chưa hỗ trợ tài khoản tín dụng.");
        if (from.getBalance().compareTo(request.amount()) < 0) throw new IllegalArgumentException("Tài khoản nguồn không đủ số dư.");
        from.setBalance(from.getBalance().subtract(request.amount()));
        to.setBalance(to.getBalance().add(request.amount()));
        transferRepository.save(new com.smartenvelope.entity.AccountTransfer(workspaceContext.getCurrentWorkspace(), from, to,
                request.amount(), request.note(), currentUserService.getCurrentUser()));
    }

    @Transactional
    public void archive(Long accountId) {
        requireEditorRole();
        Long workspaceId = workspaceContext.getCurrentWorkspaceId();
        Account account = accountRepository.findById(accountId).filter(a -> a.getWorkspace().getId().equals(workspaceId))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));
        if (account.getBalance().signum() != 0) throw new IllegalArgumentException("Chỉ có thể lưu trữ tài khoản khi số dư bằng 0.");
        account.setActive(false);
    }

    @Transactional
    public void restore(Long accountId) {
        requireEditorRole();
        Account account = accountRepository.findById(accountId)
                .filter(a -> a.getWorkspace().getId().equals(workspaceContext.getCurrentWorkspaceId()))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));
        account.setActive(true);
    }

    @Transactional
    public Account createAccount(AccountRequest request) {
        requireEditorRole();
        if (request.initialBalance().scale() > 0 && request.initialBalance().stripTrailingZeros().scale() > 0) {
            throw new IllegalArgumentException("Số tiền phải là số nguyên đồng Việt Nam.");
        }
        if (request.type() == com.smartenvelope.enums.AccountType.CREDIT)
            throw new IllegalArgumentException("Tài khoản tín dụng chưa hỗ trợ quản lý hạn mức và dư nợ. Hãy chọn tiền mặt, ngân hàng hoặc tiết kiệm.");
        Account account = new Account(workspaceContext.getCurrentWorkspace(), request.name().trim(),
                request.type(), request.initialBalance(), "VND");
        return accountRepository.save(account);
    }

    public Account getAccount(Long id) {
        return accountRepository.findById(id)
                .filter(a -> a.getWorkspace().getId().equals(workspaceContext.getCurrentWorkspaceId()))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));
    }

    @Transactional
    public void updateAccount(Long id, AccountRequest request) {
        requireEditorRole();
        Account account = getAccount(id);
        if (request.type() == com.smartenvelope.enums.AccountType.CREDIT)
            throw new IllegalArgumentException("Loại tín dụng chưa được hỗ trợ.");
        if (account.getType() != request.type() && !transactionRepository.findByAccountId(id).isEmpty())
            throw new IllegalArgumentException("Không thể đổi loại tài khoản đã có lịch sử giao dịch; hãy tạo tài khoản mới.");
        account.setName(request.name().trim());
        account.setType(request.type());
    }

    private void requireEditorRole() {
        var role = workspaceContext.getCurrentUserRoleInWorkspace(workspaceContext.getCurrentWorkspaceId())
                .orElseThrow(() -> new AccessDeniedException("Bạn không có quyền sửa quỹ này."));
        if (role.name().equals("VIEWER")) throw new AccessDeniedException("Quyền xem không cho phép sửa tài khoản.");
    }
}
