ALTER TABLE accounts ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE;

CREATE TABLE account_transfers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    workspace_id BIGINT NOT NULL,
    from_account_id BIGINT NOT NULL,
    to_account_id BIGINT NOT NULL,
    amount DECIMAL(19, 0) NOT NULL,
    note VARCHAR(255) NULL,
    created_by BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_account_transfers_workspace FOREIGN KEY (workspace_id) REFERENCES workspaces (id) ON DELETE RESTRICT,
    CONSTRAINT fk_account_transfers_from FOREIGN KEY (from_account_id) REFERENCES accounts (id) ON DELETE RESTRICT,
    CONSTRAINT fk_account_transfers_to FOREIGN KEY (to_account_id) REFERENCES accounts (id) ON DELETE RESTRICT,
    CONSTRAINT fk_account_transfers_user FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE RESTRICT,
    INDEX idx_account_transfers_workspace (workspace_id),
    INDEX idx_account_transfers_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
