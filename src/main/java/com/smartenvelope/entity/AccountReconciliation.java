package com.smartenvelope.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor @Entity @Table(name = "account_reconciliations")
public class AccountReconciliation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "workspace_id", nullable = false) private Workspace workspace;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "account_id", nullable = false) private Account account;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "adjusted_by", nullable = false) private User adjustedBy;
    @Column(name = "previous_balance", nullable = false, precision = 19, scale = 0) private BigDecimal previousBalance;
    @Column(name = "actual_balance", nullable = false, precision = 19, scale = 0) private BigDecimal actualBalance;
    @Column(name = "note", length = 255) private String note;
    @Column(name = "created_at", nullable = false, updatable = false) private LocalDateTime createdAt;

    public AccountReconciliation(Workspace workspace, Account account, User user, BigDecimal previous, BigDecimal actual, String note) {
        this.workspace = workspace; this.account = account; this.adjustedBy = user;
        this.previousBalance = previous; this.actualBalance = actual; this.note = note;
    }
    @PrePersist void onCreate() { createdAt = LocalDateTime.now(); }
}
