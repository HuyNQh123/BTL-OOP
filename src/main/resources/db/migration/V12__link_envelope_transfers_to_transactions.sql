ALTER TABLE envelope_transfers
    ADD COLUMN transaction_id BIGINT NULL,
    ADD CONSTRAINT fk_transfers_transaction
        FOREIGN KEY (transaction_id) REFERENCES transactions (id) ON DELETE RESTRICT,
    ADD INDEX idx_transfers_transaction (transaction_id);
