ALTER TABLE app_user ADD COLUMN failed_login_attempts INT NOT NULL DEFAULT 0;
ALTER TABLE app_user ADD COLUMN login_locked_until TIMESTAMP(6) NULL;
