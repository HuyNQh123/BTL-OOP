ALTER TABLE piggy_bank_entries
    ADD COLUMN destination_envelope_id BIGINT NULL,
    ADD CONSTRAINT fk_entries_destination_envelope
        FOREIGN KEY (destination_envelope_id) REFERENCES envelopes (id) ON DELETE SET NULL,
    ADD INDEX idx_entries_destination_envelope (destination_envelope_id);
