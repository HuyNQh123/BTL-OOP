package com.smartenvelope.repository;

import com.smartenvelope.entity.Transaction;
import com.smartenvelope.enums.TransactionStatus;
import com.smartenvelope.enums.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Repository thao tác dữ liệu với bảng transactions. Phụ trách bởi: Thành viên
 * 3 (Transaction & Ledger Processing).
 */
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    List<Transaction> findByWorkspaceId(Long workspaceId);

    List<Transaction> findByAccountId(Long accountId);

    List<Transaction> findByEnvelopeId(Long envelopeId);

    List<Transaction> findByWorkspaceIdAndTransactionDateBetween(Long workspaceId,
            LocalDate startDate, LocalDate endDate);

    List<Transaction> findByUserIdAndWorkspaceIdAndTransactionDateBetween(Long userId, Long workspaceId,
            LocalDate startDate, LocalDate endDate);

    List<Transaction> findByWorkspaceIdAndType(Long workspaceId, TransactionType type);

    List<Transaction> findByWorkspaceIdAndStatus(Long workspaceId, TransactionStatus status);

    boolean existsByCategoryId(Long categoryId);

    boolean existsByEnvelopeId(Long envelopeId);

    @Query("SELECT t FROM Transaction t WHERE t.workspace.id = :workspaceId ORDER BY t.transactionDate DESC, t.id DESC")
    List<Transaction> findRecentTransactions(
            @Param("workspaceId")
            Long workspaceId);

    @Query(value = "SELECT t FROM Transaction t WHERE t.workspace.id = :workspaceId "
            + "AND (:startDate IS NULL OR t.transactionDate >= :startDate) "
            + "AND (:endDate IS NULL OR t.transactionDate <= :endDate) "
            + "AND (:type IS NULL OR t.type = :type) "
            + "AND (:accountId IS NULL OR t.account.id = :accountId) "
            + "AND (:status IS NULL OR t.status = :status) "
            + "AND (:keyword IS NULL OR LOWER(COALESCE(t.note, '')) LIKE LOWER(CONCAT('%', :keyword, '%')) "
            + "OR LOWER(t.category.name) LIKE LOWER(CONCAT('%', :keyword, '%'))) "
            + "ORDER BY t.transactionDate DESC, t.id DESC",
            countQuery = "SELECT COUNT(t) FROM Transaction t WHERE t.workspace.id = :workspaceId "
                    + "AND (:startDate IS NULL OR t.transactionDate >= :startDate) "
                    + "AND (:endDate IS NULL OR t.transactionDate <= :endDate) "
                    + "AND (:type IS NULL OR t.type = :type) "
                    + "AND (:accountId IS NULL OR t.account.id = :accountId) "
                    + "AND (:status IS NULL OR t.status = :status) "
                    + "AND (:keyword IS NULL OR LOWER(COALESCE(t.note, '')) LIKE LOWER(CONCAT('%', :keyword, '%')) "
                    + "OR LOWER(t.category.name) LIKE LOWER(CONCAT('%', :keyword, '%')))" )
    Page<Transaction> search(@Param("workspaceId") Long workspaceId,
            @Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate,
            @Param("type") TransactionType type, @Param("accountId") Long accountId,
            @Param("status") TransactionStatus status, @Param("keyword") String keyword, Pageable pageable);
}
