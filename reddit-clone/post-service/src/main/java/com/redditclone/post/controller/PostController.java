package com.redditclone.post.controller;

import com.redditclone.post.dto.*;
import com.redditclone.post.service.PostService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Posts", description = "Post management endpoints")
public class PostController {
    private final PostService postService;

    public PostController(PostService postService) {
        this.postService = postService;
    }

    @PostMapping({"/posts", "/api/v1/posts"})
    @Operation(summary = "Create a new post")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<ApiResponse<PostResponse>> createPost(
        @Valid @RequestBody CreatePostRequest request,
        @RequestHeader("X-User-Id") Long userId,
        @RequestHeader(value = "X-User-Name", required = false) String username
    ) {
        PostResponse response = postService.createPost(request, userId, username);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.created("POST_CREATE_SUCCESS", "Post created successfully", response));
    }

    @GetMapping({"/posts/{id}", "/api/v1/posts/{id}"})
    @Operation(summary = "Get post by ID (cached)")
    public ResponseEntity<ApiResponse<PostResponse>> getPost(
        @PathVariable Long id,
        @RequestHeader(value = "X-User-Id", required = false) Long userId
    ) {
        PostResponse response = postService.getPost(id, userId);
        return ResponseEntity.ok(ApiResponse.ok("POST_FETCH_SUCCESS", "Post retrieved successfully", response));
    }

    @PutMapping({"/posts/{id}", "/api/v1/posts/{id}"})
    @Operation(summary = "Update a post (author only)")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<ApiResponse<PostResponse>> updatePost(
        @PathVariable Long id,
        @Valid @RequestBody UpdatePostRequest request,
        @RequestHeader("X-User-Id") Long userId
    ) {
        PostResponse response = postService.updatePost(id, request, userId);
        return ResponseEntity.ok(ApiResponse.ok("POST_UPDATE_SUCCESS", "Post updated successfully", response));
    }

    @DeleteMapping({"/posts/{id}", "/api/v1/posts/{id}"})
    @Operation(summary = "Delete a post (author or moderator)")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<ApiResponse<Void>> deletePost(
        @PathVariable Long id,
        @RequestHeader("X-User-Id") Long userId
    ) {
        postService.deletePost(id, userId);
        return ResponseEntity.ok(ApiResponse.ok("POST_DELETE_SUCCESS", "Post deleted successfully", null));
    }

    @GetMapping({"/posts", "/api/v1/posts"})
    @Operation(summary = "Get discovery / public posts feed (paginated, sort=new|top)")
    public ResponseEntity<ApiResponse<PagedResponse<PostResponse>>> getPublicFeed(
        @RequestParam(defaultValue = "new") String sort,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestHeader(value = "X-User-Id", required = false) Long userId
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<PostResponse> response = postService.getPublicFeed(sort, pageable, userId);
        return ResponseEntity.ok(ApiResponse.ok(
            "POSTS_FETCH_SUCCESS",
            "Public posts feed retrieved successfully",
            PagedResponse.from(response)
        ));
    }

    @GetMapping({
        "/communities/{communityId}/posts",
        "/api/v1/communities/{communityId}/posts",
        "/posts/community/{communityId}",
        "/api/v1/posts/community/{communityId}"
    })
    @Operation(summary = "Get posts by community (paginated, sort=new|top)")
    public ResponseEntity<ApiResponse<PagedResponse<PostResponse>>> listPostsByCommunity(
        @PathVariable Long communityId,
        @RequestParam(defaultValue = "new") String sort,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestHeader(value = "X-User-Id", required = false) Long userId
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<PostResponse> response = postService.listPostsByCommunity(communityId, sort, pageable, userId);
        return ResponseEntity.ok(ApiResponse.ok(
            "COMMUNITY_POSTS_FETCH_SUCCESS",
            "Community posts retrieved successfully",
            PagedResponse.from(response)
        ));
    }

    @GetMapping({
        "/posts/search",
        "/api/v1/posts/search"
    })
    @Operation(summary = "Search posts by keyword (paginated)")
    public ResponseEntity<ApiResponse<PagedResponse<PostResponse>>> searchPosts(
        @RequestParam("q") String query,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestHeader(value = "X-User-Id", required = false) Long userId
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<PostResponse> response = postService.searchPosts(query, pageable, userId);
        return ResponseEntity.ok(ApiResponse.ok(
            "POSTS_SEARCH_SUCCESS",
            "Matching posts retrieved successfully",
            PagedResponse.from(response)
        ));
    }

    @GetMapping({
        "/users/{userId}/feed",
        "/api/v1/users/{userId}/feed",
        "/posts/user/{userId}/feed",
        "/api/v1/posts/user/{userId}/feed"
    })
    @Operation(summary = "Get user's feed from joined communities (paginated, sort=new|top)")
    public ResponseEntity<ApiResponse<FeedResponse>> getUserFeed(
        @PathVariable Long userId,
        @RequestParam(defaultValue = "new") String sort,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        FeedResponse response = postService.getUserFeed(userId, sort, pageable);
        return ResponseEntity.ok(ApiResponse.ok(
            "USER_FEED_FETCH_SUCCESS",
            "User feed retrieved successfully",
            response
        ));
    }
}
