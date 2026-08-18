-- V1__init_post_schema.sql
-- Post service database schema

CREATE TABLE IF NOT EXISTS posts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    author_id BIGINT NOT NULL,
    community_id BIGINT NOT NULL,
    title VARCHAR(300) NOT NULL,
    body LONGTEXT NOT NULL,
    post_type VARCHAR(50) NOT NULL DEFAULT 'TEXT',
    score BIGINT NOT NULL DEFAULT 0,
    comment_count BIGINT NOT NULL DEFAULT 0,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_community_id_deleted (community_id, deleted),
    INDEX idx_author_id (author_id),
    INDEX idx_created_at (created_at),
    INDEX idx_community_deleted_created (community_id, deleted, created_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
