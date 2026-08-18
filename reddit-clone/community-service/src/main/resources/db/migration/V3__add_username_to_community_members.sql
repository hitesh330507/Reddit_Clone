-- V3__add_username_to_community_members.sql
-- Add username column to community_members table for fast user directory lookups

ALTER TABLE community_members ADD COLUMN IF NOT EXISTS username VARCHAR(100);

-- Backfill usernames from community_join_requests if available
UPDATE community_members cm
JOIN community_join_requests cjr ON cm.community_id = cjr.community_id AND cm.user_id = cjr.user_id
SET cm.username = cjr.username
WHERE cm.username IS NULL AND cjr.username IS NOT NULL;
