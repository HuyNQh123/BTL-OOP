package com.smartenvelope.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor @Entity @Table(name = "account_transfers")
public class AccountTransfer {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "workspace_id", nullable = false) private Workspace workspace;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "from_account_id", nullable = false) private Account fromAccount;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "to_account_id", nullable = false) private Account toAccount;
    @Column(nullable = false, precision = 19, scale = 0) private BigDecimal amount;
    @Column(length = 255) private String note;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "created_by", nullable = false) private User createdBy;
    @Column(nullable = false, updatable = false) private LocalDateTime createdAt;

    public AccountTransfer(Workspace workspace, Account from, Account to, BigDecimal amount, String note, User user) {
        this.workspace = workspace; this.fromAccount = from; this.toAccount = to; this.amount = amount;
        this.note = note; this.createdBy = user;
    }
    @PrePersist void onCreate() { createdAt = LocalDateTime.now(); }
}
