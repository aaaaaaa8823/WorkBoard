ALTER TABLE posts
    ADD COLUMN IF NOT EXISTS space VARCHAR(16) NOT NULL DEFAULT 'DISCUSSION';

ALTER TABLE posts
    ADD COLUMN IF NOT EXISTS publication VARCHAR(16) NOT NULL DEFAULT 'PUBLISHED';

ALTER TABLE posts
    DROP CONSTRAINT IF EXISTS posts_space_check;
ALTER TABLE posts
    ADD CONSTRAINT posts_space_check
        CHECK (space IN ('DISCUSSION', 'TRAINING'));

ALTER TABLE posts
    DROP CONSTRAINT IF EXISTS posts_publication_check;
ALTER TABLE posts
    ADD CONSTRAINT posts_publication_check
        CHECK (publication IN ('DRAFT', 'PUBLISHED'));;