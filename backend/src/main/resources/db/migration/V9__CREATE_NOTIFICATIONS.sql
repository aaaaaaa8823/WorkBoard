CREATE TABLE IF NOT EXISTS notifications (
                                             id              BIGSERIAL PRIMARY KEY,
                                             user_id         BIGINT       NOT NULL REFERENCES users(id),
                                             type            VARCHAR(32)  NOT NULL,
                                             title           VARCHAR(255) NOT NULL,
                                             body            VARCHAR(1000),
                                             entity_type     VARCHAR(32),
                                             entity_id       BIGINT,
                                             read_at         TIMESTAMP,
                                             created_at      TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_notifications_user_created
    ON notifications (user_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_notifications_user_unread
    ON notifications (user_id)
    WHERE read_at IS NULL;