package com.redditclone.comment.controller;

import com.redditclone.comment.dto.*;
import com.redditclone.comment.service.CommentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Comments", description = "Comment and nested reply hierarchy endpoints")
public class CommentController {
    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @PostMapping({"/posts/{postId}/comments", "/api/v1/posts/{postId}/comments"})
    @Operation(summary = "Create a top-level comment on a post")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<ApiResponse<CommentResponse>> createTopLevelComment(
        @PathVariable Long postId,
        @Valid @RequestBody CreateCommentRequest request,
        @RequestHeader("X-User-Id") Long userId,
        @RequestHeader(value = "X-User-Name", required = false) String username
    ) {
        CommentResponse response = commentService.createTopLevelComment(postId, request, userId, username);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.created("COMMENT_CREATE_SUCCESS", "Comment created successfully", response));
    }

    @PostMapping({"/comments/{commentId}/replies", "/api/v1/comments/{commentId}/replies"})
    @Operation(summary = "Create a reply to an existing comment")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<ApiResponse<CommentResponse>> createReply(
        @PathVariable String commentId,
        @Valid @RequestBody CreateCommentRequest request,
        @RequestHeader("X-User-Id") Long userId,
        @RequestHeader(value = "X-User-Name", required = false) String username
    ) {
        CommentResponse response = commentService.createReply(commentId, request, userId, username);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.created("COMMENT_REPLY_SUCCESS", "Reply created successfully", response));
    }

    @GetMapping({"/posts/{postId}/comments", "/api/v1/posts/{postId}/comments"})
    @Operation(summary = "Get paginated top-level comments for a post")
    public ResponseEntity<ApiResponse<CursorPageResponse<CommentResponse>>> listTopLevelComments(
        @PathVariable Long postId,
        @RequestParam(defaultValue = "new") String sort,
        @RequestParam(defaultValue = "20") int limit,
        @RequestParam(required = false) String cursor
    ) {
        CursorPageResponse<CommentResponse> response = commentService.listTopLevelComments(postId, sort, limit, cursor);
        return ResponseEntity.ok(ApiResponse.ok("COMMENT_LIST_FETCH_SUCCESS", "Comments retrieved successfully", response));
    }

    @GetMapping({"/comments/{commentId}/replies", "/api/v1/comments/{commentId}/replies"})
    @Operation(summary = "Get direct replies to a comment (branch loading)")
    public ResponseEntity<ApiResponse<CursorPageResponse<CommentResponse>>> listDirectReplies(
        @PathVariable String commentId,
        @RequestParam(defaultValue = "new") String sort,
        @RequestParam(defaultValue = "20") int limit,
        @RequestParam(required = false) String cursor
    ) {
        CursorPageResponse<CommentResponse> response = commentService.listDirectReplies(commentId, sort, limit, cursor);
        return ResponseEntity.ok(ApiResponse.ok("COMMENT_REPLIES_FETCH_SUCCESS", "Replies retrieved successfully", response));
    }

    @GetMapping({"/comments/{commentId}", "/api/v1/comments/{commentId}"})
    @Operation(summary = "Get single comment with ancestor hierarchy path")
    public ResponseEntity<ApiResponse<CommentDetailResponse>> getCommentWithAncestors(
        @PathVariable String commentId
    ) {
        CommentDetailResponse response = commentService.getCommentWithAncestors(commentId);
        return ResponseEntity.ok(ApiResponse.ok("COMMENT_ANCESTORS_FETCH_SUCCESS", "Comment details and ancestor path retrieved successfully", response));
    }

    @PutMapping({"/comments/{commentId}", "/api/v1/comments/{commentId}"})
    @Operation(summary = "Edit comment content (author only)")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<ApiResponse<CommentResponse>> updateComment(
        @PathVariable String commentId,
        @Valid @RequestBody UpdateCommentRequest request,
        @RequestHeader("X-User-Id") Long userId
    ) {
        CommentResponse response = commentService.updateComment(commentId, request, userId);
        return ResponseEntity.ok(ApiResponse.ok("COMMENT_UPDATE_SUCCESS", "Comment updated successfully", response));
    }

    @DeleteMapping({"/comments/{commentId}", "/api/v1/comments/{commentId}"})
    @Operation(summary = "Tombstone delete a comment (author only)")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<ApiResponse<Void>> deleteComment(
        @PathVariable String commentId,
        @RequestHeader("X-User-Id") Long userId
    ) {
        commentService.deleteComment(commentId, userId);
        return ResponseEntity.ok(ApiResponse.ok("COMMENT_DELETE_SUCCESS", "Comment deleted successfully", null));
    }

    @PostMapping({"/comments/{commentId}/vote", "/api/v1/comments/{commentId}/vote"})
    @Operation(summary = "Placeholder vote on a comment (increments/decrements score)")
    public ResponseEntity<ApiResponse<CommentResponse>> voteComment(
        @PathVariable String commentId,
        @Valid @RequestBody VoteCommentRequest request
    ) {
        CommentResponse response = commentService.voteComment(commentId, request.direction());
        return ResponseEntity.ok(ApiResponse.ok("COMMENT_VOTE_SUCCESS", "Comment vote recorded successfully", response));
    }
}
