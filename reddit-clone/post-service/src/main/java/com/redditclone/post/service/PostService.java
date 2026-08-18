package com.redditclone.post.service;

import com.redditclone.post.dto.*;
import com.redditclone.post.entity.Post;
import com.redditclone.post.exception.CommunityServiceException;
import com.redditclone.post.exception.NotCommunityMemberException;
import com.redditclone.post.exception.PostNotFoundException;
import com.redditclone.post.exception.UnauthorizedException;
import com.redditclone.post.repository.PostRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
@Transactional
public class PostService {
    private static final Logger logger = LoggerFactory.getLogger(PostService.class);
    private static final long CACHE_TTL_MINUTES = 30;

    private final PostRepository postRepository;
    private final RedisTemplate<String, Post> redisTemplate;
    private final RestTemplate restTemplate;

    @Value("${community-service.url:http://localhost:8082}")
    private String communityServiceUrl;

    public PostService(
        PostRepository postRepository,
        RedisTemplate<String, Post> redisTemplate,
        RestTemplate restTemplate
    ) {
        this.postRepository = postRepository;
        this.redisTemplate = redisTemplate;
        this.restTemplate = restTemplate;
    }

    public PostResponse createPost(CreatePostRequest request, Long userId) {
        return createPost(request, userId, null);
    }

    public PostResponse createPost(CreatePostRequest request, Long userId, String username) {
        // Verify user is a member of the community
        boolean isMember = verifyCommunityMembership(request.communityId(), userId);
        if (!isMember) {
            throw new NotCommunityMemberException(
                "User is not a member of community " + request.communityId()
            );
        }

        String authorUsername = (username != null && !username.isBlank()) ? username : "user_" + userId;
        String communityName = fetchCommunityName(request.communityId());

        Post post = new Post();
        post.setAuthorId(userId);
        post.setAuthorUsername(authorUsername);
        post.setCommunityId(request.communityId());
        post.setCommunityName(communityName);
        post.setTitle(request.title());
        post.setBody(request.body());
        post.setPostType(request.postType() != null ? request.postType() : "TEXT");
        post.setScore(0L);
        post.setCommentCount(0L);
        post.setDeleted(false);

        Post savedPost = postRepository.save(post);
        logger.info("Post created: {} by user {} ({}) in community {}", savedPost.getId(), userId, authorUsername, request.communityId());

        // Cache the new post
        cachePost(savedPost);

        return toPostResponse(savedPost);
    }

    @Transactional(readOnly = true)
    public PostResponse getPost(Long postId) {
        return getPost(postId, null);
    }

    @Transactional(readOnly = true)
    public PostResponse getPost(Long postId, Long userId) {
        // Try to get from cache first (cache-aside pattern)
        Post cachedPost = getPostFromCache(postId);
        if (cachedPost != null) {
            if (Boolean.TRUE.equals(cachedPost.getDeleted())) {
                throw new PostNotFoundException("Post not found");
            }
            if (!verifyCommunityAccess(cachedPost.getCommunityId(), userId)) {
                throw new NotCommunityMemberException("This is a private community. You must join to access this post.");
            }
            logger.info("Cache hit for post {}", postId);
            return toPostResponse(cachedPost);
        }

        logger.info("Cache miss for post {}, fetching from database", postId);
        Post post = postRepository.findById(postId)
            .orElseThrow(() -> new PostNotFoundException("Post not found"));

        if (Boolean.TRUE.equals(post.getDeleted())) {
            throw new PostNotFoundException("Post not found");
        }

        if (!verifyCommunityAccess(post.getCommunityId(), userId)) {
            throw new NotCommunityMemberException("This is a private community. You must join to access this post.");
        }

        // Cache the post for future requests
        cachePost(post);

        return toPostResponse(post);
    }

    public PostResponse updatePost(Long postId, UpdatePostRequest request, Long userId) {
        Post post = postRepository.findById(postId)
            .orElseThrow(() -> new PostNotFoundException("Post not found"));

        if (!post.getAuthorId().equals(userId)) {
            throw new UnauthorizedException("Only the post author can update this post");
        }

        if (Boolean.TRUE.equals(post.getDeleted())) {
            throw new PostNotFoundException("Post not found");
        }

        post.setTitle(request.title());
        post.setBody(request.body());
        post.setUpdatedAt(Instant.now());

        Post updatedPost = postRepository.save(post);
        logger.info("Post {} updated by user {}", postId, userId);

        // Invalidate cache
        invalidatePostCache(postId);

        return toPostResponse(updatedPost);
    }

    public void deletePost(Long postId, Long userId) {
        Post post = postRepository.findById(postId)
            .orElseThrow(() -> new PostNotFoundException("Post not found"));

        if (!post.getAuthorId().equals(userId) && !isUserCommunityModerator(post.getCommunityId(), userId)) {
            throw new UnauthorizedException("Only the post author or a moderator can delete this post");
        }

        post.setDeleted(true);
        post.setUpdatedAt(Instant.now());
        postRepository.save(post);
        logger.info("Post {} deleted by user {}", postId, userId);

        // Invalidate cache
        invalidatePostCache(postId);
    }

    @Transactional(readOnly = true)
    public Page<PostResponse> listPostsByCommunity(Long communityId, String sort, Pageable pageable) {
        return listPostsByCommunity(communityId, sort, pageable, null);
    }

    @Transactional(readOnly = true)
    public Page<PostResponse> listPostsByCommunity(Long communityId, String sort, Pageable pageable, Long userId) {
        if (!verifyCommunityAccess(communityId, userId)) {
            throw new NotCommunityMemberException("This is a private community. You must join to access its posts.");
        }

        Page<Post> posts;
        if ("top".equalsIgnoreCase(sort)) {
            posts = postRepository.findByCommunityIdAndDeletedFalseOrderByScoreDescCreatedAtDesc(
                communityId, pageable
            );
        } else {
            posts = postRepository.findByCommunityIdAndDeletedFalseOrderByCreatedAtDesc(
                communityId, pageable
            );
        }
        return posts.map(this::toPostResponse);
    }

    @Transactional(readOnly = true)
    public Page<PostResponse> searchPosts(String query, Pageable pageable, Long userId) {
        if (query == null || query.isBlank()) {
            return Page.empty(pageable);
        }
        Page<Post> posts = postRepository.searchPosts(query.trim(), pageable);
        java.util.List<PostResponse> filtered = posts.getContent().stream()
            .filter(p -> verifyCommunityAccess(p.getCommunityId(), userId))
            .map(this::toPostResponse)
            .toList();

        return new org.springframework.data.domain.PageImpl<>(
            filtered, pageable, posts.getTotalElements()
        );
    }

    @Transactional(readOnly = true)
    public Page<PostResponse> getPublicFeed(String sort, Pageable pageable, Long userId) {
        Page<Post> posts;
        if ("top".equalsIgnoreCase(sort)) {
            posts = postRepository.findByDeletedFalseOrderByScoreDescCreatedAtDesc(pageable);
        } else {
            posts = postRepository.findByDeletedFalseOrderByCreatedAtDesc(pageable);
        }

        java.util.List<PostResponse> filtered = posts.getContent().stream()
            .filter(p -> verifyCommunityAccess(p.getCommunityId(), userId))
            .map(this::toPostResponse)
            .toList();

        return new org.springframework.data.domain.PageImpl<>(
            filtered, pageable, posts.getTotalElements()
        );
    }

    @Transactional(readOnly = true)
    public FeedResponse getUserFeed(Long userId, String sort, Pageable pageable) {
        // Get list of communities user is a member of
        Long[] communityIds = getCommunityIds(userId);

        if (communityIds.length == 0) {
            return new FeedResponse(
                java.util.List.of(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                0,
                0,
                true
            );
        }

        // Fetch posts from those communities
        Page<Post> posts;
        if ("top".equalsIgnoreCase(sort)) {
            posts = postRepository.findByCommunitiesInFeedOrderByScoreDesc(
                Arrays.asList(communityIds), pageable
            );
        } else {
            posts = postRepository.findByCommunitiesInFeedOrderByCreatedAtDesc(
                Arrays.asList(communityIds), pageable
            );
        }

        return new FeedResponse(
            posts.getContent().stream().map(this::toPostResponse).toList(),
            posts.getNumber(),
            posts.getSize(),
            posts.getTotalElements(),
            posts.getTotalPages(),
            posts.isLast()
        );
    }

    public boolean verifyCommunityAccess(Long communityId, Long userId) {
        try {
            String url = communityServiceUrl + "/communities/" + communityId + "/can-access?userId=" + (userId != null ? userId : 0L);
            HttpHeaders headers = new HttpHeaders();
            if (userId != null) {
                headers.set("X-User-Id", userId.toString());
            }
            HttpEntity<?> entity = new HttpEntity<>(headers);
            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.GET, entity, Map.class);
            if (response != null && response.getBody() != null) {
                Map<?, ?> body = response.getBody();
                Map<?, ?> data = (body.get("data") instanceof Map<?, ?> m) ? m : body;
                if (data.containsKey("canAccess")) {
                    Object canAccessVal = data.get("canAccess");
                    if (canAccessVal instanceof Boolean b) {
                        return b;
                    }
                    return Boolean.parseBoolean(String.valueOf(canAccessVal));
                }
            }
            return true;
        } catch (Exception e) {
            logger.warn("Failed to check community access for community {} (falling back to access allowed)", communityId, e);
            return true;
        }
    }

    private boolean verifyCommunityMembership(Long communityId, Long userId) {
        try {
            String url = communityServiceUrl + "/communities/" + communityId + "/is-member?userId=" + userId;
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-User-Id", userId.toString());
            HttpEntity<?> entity = new HttpEntity<>(headers);
            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.GET, entity, Map.class);
            if (response != null && response.getBody() != null) {
                Map<?, ?> body = response.getBody();
                Object data = body.get("data") != null ? body.get("data") : body.get("isMember");
                if (data instanceof Boolean b) {
                    return b;
                }
                return data != null && Boolean.parseBoolean(String.valueOf(data));
            }
            return false;
        } catch (RestClientException e) {
            logger.error("Failed to verify community membership for user {} in community {}", userId, communityId, e);
            throw new CommunityServiceException("Failed to verify community membership", e);
        }
    }

    private boolean isUserCommunityModerator(Long communityId, Long userId) {
        try {
            String url = communityServiceUrl + "/communities/" + communityId + "/is-moderator?userId=" + userId;
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-User-Id", userId.toString());
            HttpEntity<?> entity = new HttpEntity<>(headers);
            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.GET, entity, Map.class);
            if (response != null && response.getBody() != null) {
                Map<?, ?> body = response.getBody();
                Object data = body.get("data") != null ? body.get("data") : body.get("isModerator");
                if (data instanceof Boolean b) {
                    return b;
                }
                return data != null && Boolean.parseBoolean(String.valueOf(data));
            }
            return false;
        } catch (RestClientException e) {
            logger.error("Failed to verify moderator status for user {} in community {}", userId, communityId, e);
            return false;
        }
    }

    private Long[] getCommunityIds(Long userId) {
        try {
            String url = communityServiceUrl + "/communities/user/" + userId + "/communities";
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-User-Id", userId.toString());
            HttpEntity<?> entity = new HttpEntity<>(headers);
            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.GET, entity, Map.class);
            if (response != null && response.getBody() != null) {
                Map<?, ?> body = response.getBody();
                Object data = body.containsKey("data") ? body.get("data") : body;
                if (data instanceof java.util.List<?> list) {
                    return list.stream().map(o -> Long.valueOf(String.valueOf(o))).toArray(Long[]::new);
                }
            }
            return new Long[0];
        } catch (RestClientException e) {
            logger.warn("Failed to get communities for user {} (returning empty feed)", userId, e);
            return new Long[0];
        }
    }

    // Cache methods
    private void cachePost(Post post) {
        try {
            String key = "post:" + post.getId();
            redisTemplate.opsForValue().set(key, post, CACHE_TTL_MINUTES, TimeUnit.MINUTES);
            logger.info("Cached post {} in Redis with TTL {} minutes", post.getId(), CACHE_TTL_MINUTES);
        } catch (Exception e) {
            logger.warn("Failed to cache post {}", post.getId(), e);
        }
    }

    private Post getPostFromCache(Long postId) {
        try {
            String key = "post:" + postId;
            return redisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            logger.warn("Failed to get post {} from cache", postId, e);
            return null;
        }
    }

    private void invalidatePostCache(Long postId) {
        try {
            String key = "post:" + postId;
            Boolean deleted = redisTemplate.delete(key);
            logger.info("Invalidated Redis cache for post {}: {}", postId, deleted);
        } catch (Exception e) {
            logger.warn("Failed to invalidate cache for post {}", postId, e);
        }
    }

    private String fetchCommunityName(Long communityId) {
        try {
            String url = communityServiceUrl + "/communities/" + communityId;
            ResponseEntity<Map> response = restTemplate.getForEntity(url, Map.class);
            if (response != null && response.getBody() != null) {
                Map<?, ?> body = response.getBody();
                Map<?, ?> data = (body.get("data") instanceof Map<?, ?> m) ? m : body;
                if (data.containsKey("name") && data.get("name") != null) {
                    return String.valueOf(data.get("name"));
                }
            }
        } catch (Exception e) {
            logger.warn("Could not fetch community name for id {}", communityId);
        }
        return "r/community_" + communityId;
    }

    private PostResponse toPostResponse(Post post) {
        String authorName = (post.getAuthorUsername() != null && !post.getAuthorUsername().isBlank())
            ? post.getAuthorUsername()
            : "user_" + post.getAuthorId();
        String commName = (post.getCommunityName() != null && !post.getCommunityName().isBlank())
            ? post.getCommunityName()
            : "r/community_" + post.getCommunityId();

        return new PostResponse(
            post.getId(),
            post.getAuthorId(),
            authorName,
            post.getCommunityId(),
            commName,
            post.getTitle(),
            post.getBody(),
            post.getPostType(),
            post.getScore(),
            post.getCommentCount(),
            post.getDeleted(),
            post.getCreatedAt(),
            post.getUpdatedAt()
        );
    }
}
