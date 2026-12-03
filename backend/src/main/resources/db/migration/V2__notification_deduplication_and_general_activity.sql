ALTER TABLE notifications ADD COLUMN dedupe_key VARCHAR(190) NULL;
CREATE UNIQUE INDEX uk_notification_dedupe_key ON notifications(dedupe_key);
ALTER TABLE activity_logs MODIFY COLUMN task_id BIGINT NULL;
