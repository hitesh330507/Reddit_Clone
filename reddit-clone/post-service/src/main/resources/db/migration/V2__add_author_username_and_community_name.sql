
-- V2__add_author_username_and_community_name.sql
-- Add author_username and community_name columns to posts table

ALTER TABLE posts
    ADD COLUMN IF NOT EXISTS author_username VARCHAR(100) NULL AFTER author_id,
    ADD COLUMN IF NOT EXISTS community_name VARCHAR(100) NULL AFTER community_id;

-- Backfill usernames and community names from existing relations
UPDATE posts p
JOIN users u ON p.author_id = u.id
SET p.author_username = u.username
WHERE p.author_username IS NULL;

UPDATE posts p
JOIN communities c ON p.community_id = c.id
SET p.community_name = c.name
WHERE p.community_name IS NULL;
