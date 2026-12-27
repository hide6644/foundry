ALTER TABLE app_user ALTER COLUMN email TYPE VARCHAR(255);
ALTER TABLE app_user ADD COLUMN deleted_at TIMESTAMPTZ;

ALTER TABLE app_user DROP CONSTRAINT uk_app_user_username;
ALTER TABLE app_user DROP CONSTRAINT uk_app_user_email;

CREATE UNIQUE INDEX uk_app_user_username_active
    ON app_user (LOWER(username))
    WHERE deleted_at IS NULL;

CREATE UNIQUE INDEX uk_app_user_email_active
    ON app_user (LOWER(email))
    WHERE deleted_at IS NULL;

CREATE INDEX idx_app_user_deleted_at ON app_user (deleted_at);
