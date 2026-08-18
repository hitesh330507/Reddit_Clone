package com.redditclone.comment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.redditclone.comment.dto.*;
import com.redditclone.comment.entity.Comment;
import com.redditclone.comment.exception.CommentNotFoundException;
import com.redditclone.comment.exception.UnauthorizedException;
import com.redditclone.comment.repository.CommentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Service
public class CommentService {
    private static final Logger log = LoggerFactory.getLogger(CommentService.class);
    private static final int MAX_ANCESTOR_DEPTH = 50;
    private static final Duration PAGE1_CACHE_TTL = Duration.ofMinutes(10);
    private static final String CHILDREN_CACHE_PREFIX = "comments:children:";
    private final CommentRepository commentRepository;
    private final MongoTemplate mongoTemplate;
    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    public CommentService(
        CommentRepository commentRepository,
        MongoTemplate mongoTemplate,
        RedisTemplate<String, Object> redisTemplate,
        ObjectMapper objectMapper
    ) {
        this.commentRepository = commentRepository;
        this.mongoTemplate = mongoTemplate;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * Create a top-level comment on a post (parentId = null).
     */
    public CommentResponse createTopLevelComment(Long postId, CreateCommentRequest request, Long userId) {
        return createTopLevelComment(postId, request, userId, null);
    }

    public CommentResponse createTopLevelComment(Long postId, CreateCommentRequest request, Long userId, String username) {
        String authorUsername = (username != null && !username.isBlank()) ? username : "user_" + userId;
        Comment comment = new Comment(postId, null, userId, authorUsername, request.content());
        Comment saved = commentRepository.save(comment);
        log.info("Created top-level comment: id={}, postId={}, authorId={}, username={}", saved.getId(), postId, userId, authorUsername);

        return CommentResponse.fromEntity(saved);
    }

    /**
     * Create a reply to an existing comment.
     * Atomically increments parent's replyCount and invalidates parent's branch cache.
     */
    public CommentResponse createReply(String parentCommentId, CreateCommentRequest request, Long userId) {
        return createReply(parentCommentId, request, userId, null);
    }

    public CommentResponse createReply(String parentCommentId, CreateCommentRequest request, Long userId, String username) {
        Comment parent = commentRepository.findById(parentCommentId)
            .orElseThrow(() -> new CommentNotFoundException("Parent comment not found with id: " + parentCommentId));

        // Atomically increment parent's replyCount
        mongoTemplate.updateFirst(
            Query.query(Criteria.where("id").is(parentCommentId)),
            new Update().inc("replyCount", 1),
            Comment.class
        );

        String authorUsername = (username != null && !username.isBlank()) ? username : "user_" + userId;
        Comment reply = new Comment(parent.getPostId(), parentCommentId, userId, authorUsername, request.content());
        Comment saved = commentRepository.save(reply);
        log.info("Created reply comment: id={}, parentId={}, authorId={}, username={}", saved.getId(), parentCommentId, userId, authorUsername);

        // Invalidate parent's first page branch cache in Redis
        invalidateChildrenCache(parentCommentId);

        return CommentResponse.fromEntity(saved);
    }

    /**
     * List paginated top-level comments for a post using cursor-based pagination.
     */
    public CursorPageResponse<CommentResponse> listTopLevelComments(Long postId, String sort, int limit, String cursor) {
        int boundedLimit = Math.min(Math.max(limit, 1), 100);
        return executeCursorQuery(postId, null, sort, boundedLimit, cursor);
    }

    /**
     * List paginated direct replies to a comment using cursor-based pagination.
     * Caches the first page in Redis (comments:children:{commentId}:page1).
     */
    @SuppressWarnings("unchecked")
    public CursorPageResponse<CommentResponse> listDirectReplies(String commentId, String sort, int limit, String cursor) {
        int boundedLimit = Math.min(Math.max(limit, 1), 100);
        boolean isFirstPage = (cursor == null || cursor.isBlank());
        String cacheKey = CHILDREN_CACHE_PREFIX + commentId + ":page1";

        // Check Redis cache for first page
        if (isFirstPage) {
            try {
                Object cached = redisTemplate.opsForValue().get(cacheKey);
                if (cached != null) {
                    log.debug("Redis cache HIT for comment replies page 1: {}", cacheKey);
                    if (cached instanceof CursorPageResponse) {
                        return (CursorPageResponse<CommentResponse>) cached;
                    }
                    String json = objectMapper.writeValueAsString(cached);
                    return objectMapper.readValue(json, objectMapper.getTypeFactory().constructParametricType(CursorPageResponse.class, CommentResponse.class));
                }
            } catch (Exception e) {
                log.warn("Redis cache read error for key {}: {}", cacheKey, e.getMessage());
            }
        }

        CursorPageResponse<CommentResponse> response = executeCursorQuery(null, commentId, sort, boundedLimit, cursor);

        // Cache first page in Redis
        if (isFirstPage) {
            try {
                redisTemplate.opsForValue().set(cacheKey, response, PAGE1_CACHE_TTL);
                log.debug("Redis cache POPULATED for comment replies page 1: {}", cacheKey);
            } catch (Exception e) {
                log.warn("Redis cache write error for key {}: {}", cacheKey, e.getMessage());
            }
        }

        return response;
    }

    /**
     * Fetch a single comment and its ancestor path up to root (capped at MAX_ANCESTOR_DEPTH = 50).
     */
    public CommentDetailResponse getCommentWithAncestors(String commentId) {
        Comment target = commentRepository.findById(commentId)
            .orElseThrow(() -> new CommentNotFoundException("Comment not found with id: " + commentId));

        List<AncestorDto> ancestors = new ArrayList<>();
        String currentParentId = target.getParentId();
        boolean truncated = false;
        int depthCount = 0;

        while (currentParentId != null && !currentParentId.isBlank()) {
            if (depthCount >= MAX_ANCESTOR_DEPTH) {
                truncated = true;
                log.warn("Ancestor walk for comment {} truncated at depth {}", commentId, MAX_ANCESTOR_DEPTH);
                break;
            }

            Optional<Comment> parentOpt = commentRepository.findById(currentParentId);
            if (parentOpt.isEmpty()) {
                break;
            }

            Comment parent = parentOpt.get();
            String snippet = null;
            if (!parent.isDeleted() && parent.getContent() != null) {
                snippet = parent.getContent().length() > 100
                    ? parent.getContent().substring(0, 100) + "..."
                    : parent.getContent();
            }

            Long author = parent.isDeleted() ? null : parent.getAuthorId();
            ancestors.add(new AncestorDto(parent.getId(), author, snippet, 0)); // Depth will be adjusted below

            currentParentId = parent.getParentId();
            depthCount++;
        }

        // Ancestors were collected from immediate parent upwards; reverse to order from Root -> Parent
        Collections.reverse(ancestors);
        List<AncestorDto> orderedAncestors = new ArrayList<>();
        for (int i = 0; i < ancestors.size(); i++) {
            AncestorDto a = ancestors.get(i);
            orderedAncestors.add(new AncestorDto(a.id(), a.authorId(), a.contentSnippet(), i));
        }

        int totalDepth = orderedAncestors.size();
        return new CommentDetailResponse(CommentResponse.fromEntity(target), orderedAncestors, totalDepth, truncated);
    }

    /**
     * Edit comment content (author only).
     */
    public CommentResponse updateComment(String commentId, UpdateCommentRequest request, Long userId) {
        Comment comment = commentRepository.findById(commentId)
            .orElseThrow(() -> new CommentNotFoundException("Comment not found with id: " + commentId));

        if (comment.isDeleted()) {
            throw new IllegalArgumentException("Cannot edit a deleted comment");
        }

        if (comment.getAuthorId() == null || !comment.getAuthorId().equals(userId)) {
            throw new UnauthorizedException("Only the author can update this comment");
        }

        comment.setContent(request.content());
        comment.setUpdatedAt(Instant.now());
        Comment updated = commentRepository.save(comment);
        log.info("Updated comment: id={}, authorId={}", commentId, userId);

        // Invalidate parent's children cache
        if (comment.getParentId() != null) {
            invalidateChildrenCache(comment.getParentId());
        }

        // TODO: publish CommentUpdatedEvent to Kafka once event streaming is implemented in Phase 5
        return CommentResponse.fromEntity(updated);
    }

    /**
     * Tombstone delete comment (retains document, parentId, and replyCount so child tree stays intact).
     */
    public void deleteComment(String commentId, Long userId) {
        Comment comment = commentRepository.findById(commentId)
            .orElseThrow(() -> new CommentNotFoundException("Comment not found with id: " + commentId));

        if (comment.getAuthorId() == null || !comment.getAuthorId().equals(userId)) {
            throw new UnauthorizedException("Only the author can delete this comment");
        }

        comment.setDeleted(true);
        comment.setContent("[deleted]");
        comment.setUpdatedAt(Instant.now());
        commentRepository.save(comment);
        log.info("Tombstoned comment: id={}, authorId={}", commentId, userId);

        // Invalidate parent's children cache
        if (comment.getParentId() != null) {
            invalidateChildrenCache(comment.getParentId());
        }

        // TODO: publish CommentDeletedEvent to Kafka once event streaming is implemented in Phase 5
    }

    /**
     * Placeholder vote endpoint: increments/decrements score directly in MongoDB.
     */
    public CommentResponse voteComment(String commentId, int direction) {
        // TODO: replace with Vote Service + Redis counter once Phase 5b is built
        Comment updated = mongoTemplate.findAndModify(
            Query.query(Criteria.where("id").is(commentId)),
            new Update().inc("score", direction).set("updatedAt", Instant.now()),
            FindAndModifyOptions.options().returnNew(true),
            Comment.class
        );

        if (updated == null) {
            throw new CommentNotFoundException("Comment not found with id: " + commentId);
        }

        if (updated.getParentId() != null) {
            invalidateChildrenCache(updated.getParentId());
        }

        return CommentResponse.fromEntity(updated);
    }

    // =========================================================================
    // Helper Methods: Cursor Pagination & Caching
    // =========================================================================

    private CursorPageResponse<CommentResponse> executeCursorQuery(
        Long postId,
        String parentId,
        String sort,
        int limit,
        String cursor
    ) {
        Query query = new Query();
        Criteria baseCriteria = new Criteria();

        if (postId != null) {
            baseCriteria = Criteria.where("postId").is(postId).and("parentId").is(null);
        } else if (parentId != null) {
            baseCriteria = Criteria.where("parentId").is(parentId);
        }

        boolean isTopSort = "top".equalsIgnoreCase(sort);

        if (isTopSort) {
            query.with(Sort.by(Sort.Direction.DESC, "score").and(Sort.by(Sort.Direction.DESC, "_id")));
        } else {
            query.with(Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "_id")));
        }

        // Apply cursor condition if present
        if (cursor != null && !cursor.isBlank()) {
            CursorData cursorData = decodeCursor(cursor);
            if (cursorData != null) {
                if (isTopSort) {
                    Criteria cursorCriteria = new Criteria().orOperator(
                        Criteria.where("score").lt(cursorData.score),
                        Criteria.where("score").is(cursorData.score).and("_id").lt(cursorData.id)
                    );
                    query.addCriteria(new Criteria().andOperator(baseCriteria, cursorCriteria));
                } else {
                    Instant cursorDate = Instant.ofEpochMilli(cursorData.timestamp);
                    Criteria cursorCriteria = new Criteria().orOperator(
                        Criteria.where("createdAt").lt(cursorDate),
                        Criteria.where("createdAt").is(cursorDate).and("_id").lt(cursorData.id)
                    );
                    query.addCriteria(new Criteria().andOperator(baseCriteria, cursorCriteria));
                }
            } else {
                query.addCriteria(baseCriteria);
            }
        } else {
            query.addCriteria(baseCriteria);
        }

        query.limit(limit + 1);

        List<Comment> results = mongoTemplate.find(query, Comment.class);
        boolean hasMore = results.size() > limit;
        List<Comment> itemsToReturn = hasMore ? results.subList(0, limit) : results;

        String nextCursor = null;
        if (hasMore && !itemsToReturn.isEmpty()) {
            Comment lastItem = itemsToReturn.get(itemsToReturn.size() - 1);
            nextCursor = encodeCursor(lastItem, isTopSort);
        }

        List<CommentResponse> responseList = itemsToReturn.stream()
            .map(CommentResponse::fromEntity)
            .toList();

        return new CursorPageResponse<>(responseList, nextCursor, hasMore);
    }

    private String encodeCursor(Comment comment, boolean isTopSort) {
        try {
            String raw;
            if (isTopSort) {
                raw = "top:" + comment.getScore() + ":" + comment.getId();
            } else {
                raw = "new:" + comment.getCreatedAt().toEpochMilli() + ":" + comment.getId();
            }
            return Base64.getUrlEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return null;
        }
    }

    private CursorData decodeCursor(String cursor) {
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(cursor);
            String raw = new String(decoded, StandardCharsets.UTF_8);
            String[] parts = raw.split(":", 3);
            if (parts.length < 3) return null;

            if ("top".equals(parts[0])) {
                return new CursorData(Long.parseLong(parts[1]), 0, parts[2]);
            } else {
                return new CursorData(0, Long.parseLong(parts[1]), parts[2]);
            }
        } catch (Exception e) {
            log.debug("Invalid cursor format: {}", cursor);
            return null;
        }
    }

    private void invalidateChildrenCache(String parentCommentId) {
        try {
            String cacheKey = CHILDREN_CACHE_PREFIX + parentCommentId + ":page1";
            redisTemplate.delete(cacheKey);
            log.debug("Invalidated Redis cache for key: {}", cacheKey);
        } catch (Exception e) {
            log.warn("Failed to invalidate Redis cache for parent {}: {}", parentCommentId, e.getMessage());
        }
    }

    private record CursorData(long score, long timestamp, String id) {}
}
