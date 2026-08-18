package com.redditclone.comment.event;

import java.time.Instant;

public record CommentCreatedEvent(
    String commentId,
    Long postId,
    String parentId,
    Long authorId,
    Instant createdAt
) {
    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String commentId;
        private Long postId;
        private String parentId;
        private Long authorId;
        private Instant createdAt;

        public Builder commentId(String commentId) {
            this.commentId = commentId;
            return this;
        }

        public Builder postId(Long postId) {
            this.postId = postId;
            return this;
        }

        public Builder parentId(String parentId) {
            this.parentId = parentId;
            return this;
        }

        public Builder authorId(Long authorId) {
            this.authorId = authorId;
            return this;
        }

        public Builder createdAt(Instant createdAt) {
            this.createdAt = createdAt;
            return this;
        }

        public CommentCreatedEvent build() {
            return new CommentCreatedEvent(commentId, postId, parentId, authorId, createdAt);
        }
    }
}
