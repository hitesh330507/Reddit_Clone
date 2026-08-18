package com.redditclone.comment.dto;

import com.redditclone.comment.entity.Comment;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Comment details response")
public record CommentResponse(
    @Schema(description = "Comment ID", example = "60c72b2f9b1d8b2bad567890")
    String id,

    @Schema(description = "Associated Post ID", example = "1")
    Long postId,

    @Schema(description = "Parent Comment ID (null if top-level)", example = "60c72b2f9b1d8b2bad123456")
    String parentId,

    @Schema(description = "Author user ID (null if deleted)", example = "42")
    Long authorId,

    @Schema(description = "Author username (null if deleted)", example = "alice")
    String authorUsername,

    @Schema(description = "Comment content (null if deleted)", example = "Great observation!")
    String content,

    @Schema(description = "Comment vote score", example = "15")
    long score,

    @Schema(description = "Number of direct replies", example = "3")
    long replyCount,

    @Schema(description = "Creation timestamp")
    Instant createdAt,

    @Schema(description = "Last update timestamp")
    Instant updatedAt,

    @Schema(description = "Whether the comment has been tombstoned/deleted", example = "false")
    boolean deleted
) {
    public static CommentResponse fromEntity(Comment comment) {
        if (comment == null) {
            return null;
        }
        if (comment.isDeleted()) {
            return new CommentResponse(
                comment.getId(),
                comment.getPostId(),
                comment.getParentId(),
                null,       // Mask authorId for deleted comments
                null,       // Mask authorUsername for deleted comments
                null,       // Mask content for deleted comments
                comment.getScore(),
                comment.getReplyCount(),
                comment.getCreatedAt(),
                comment.getUpdatedAt(),
                true
            );
        }

        String authorName = (comment.getAuthorUsername() != null && !comment.getAuthorUsername().isBlank())
            ? comment.getAuthorUsername()
            : (comment.getAuthorId() != null ? "user_" + comment.getAuthorId() : null);

        return new CommentResponse(
            comment.getId(),
            comment.getPostId(),
            comment.getParentId(),
            comment.getAuthorId(),
            authorName,
            comment.getContent(),
            comment.getScore(),
            comment.getReplyCount(),
            comment.getCreatedAt(),
            comment.getUpdatedAt(),
            false
        );
    }
}
