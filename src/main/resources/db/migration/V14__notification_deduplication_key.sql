ALTER TABLE notifications ADD COLUMN dedupe_key VARCHAR(180) NULL;
CREATE UNIQUE INDEX uk_notifications_dedupe_key ON notifications (dedupe_key);
