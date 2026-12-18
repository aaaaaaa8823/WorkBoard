ALTER TABLE comments
    ADD COLUMN IF NOT EXISTS parent_id BIGINT NULL;

ALTER TABLE comments
    ADD CONSTRAINT fk_comments_parent
        FOREIGN KEY (parent_id) REFERENCES comments(id);

ALTER TABLE comments
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP NULL;