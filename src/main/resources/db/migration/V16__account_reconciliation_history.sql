CREATE TABLE account_reconciliations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    workspace_id BIGINT NOT NULL,
    account_id BIGINT NOT NULL,
    adjusted_by BIGINT NOT NULL,
    previous_balance DECIMAL(19, 0) NOT NULL,
    actual_balance DECIMAL(19, 0) NOT NULL,
    note VARCHAR(255) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_reconciliations_workspace FOREIGN KEY (workspace_id) REFERENCES workspaces (id) ON DELETE RESTRICT,
    CONSTRAINT fk_reconciliations_account FOREIGN KEY (account_id) REFERENCES accounts (id) ON DELETE RESTRICT,
    CONSTRAINT fk_reconciliations_user FOREIGN KEY (adjusted_by) REFERENCES users (id) ON DELETE RESTRICT,
    INDEX idx_reconciliations_workspace (workspace_id),
    INDEX idx_reconciliations_account (account_id),
    INDEX idx_reconciliations_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
