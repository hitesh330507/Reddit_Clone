package com.redditclone.post.service;

import com.redditclone.post.dto.CreatePostRequest;
import com.redditclone.post.dto.FeedResponse;
import com.redditclone.post.dto.PostResponse;
import com.redditclone.post.dto.UpdatePostRequest;
import com.redditclone.post.entity.Post;
import com.redditclone.post.exception.NotCommunityMemberException;
import com.redditclone.post.exception.PostNotFoundException;
import com.redditclone.post.exception.UnauthorizedException;
import com.redditclone.post.repository.PostRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PostServiceTest {

    @Mock
    private PostRepository postRepository;

    @Mock
    private RedisTemplate<String, Post> redisTemplate;

    @Mock
    private ValueOperations<String, Post> valueOperations;

    @Mock
    private RestTemplate restTemplate;

    @InjectMocks
    private PostService postService;

    private Post testPost;

    @BeforeEach
    void setUp() {
        testPost = new Post();
        testPost.setId(1L);
        testPost.setAuthorId(100L);
        testPost.setCommunityId(10L);
        testPost.setTitle("First Post");
        testPost.setBody("Hello Reddit Clone!");
        testPost.setPostType("TEXT");
        testPost.setScore(5L);
        testPost.setCommentCount(0L);
        testPost.setDeleted(false);
        testPost.setCreatedAt(Instant.now());
        testPost.setUpdatedAt(Instant.now());
    }

    @Test
    @DisplayName("Create post succeeds when user is a member of community and caches in Redis")
    void testCreatePost_Success() {
        CreatePostRequest request = new CreatePostRequest("First Post", "Hello Reddit Clone!", 10L, "TEXT");

        when(restTemplate.exchange(contains("/is-member"), eq(HttpMethod.GET), any(HttpEntity.class), eq(Map.class)))
            .thenReturn(new ResponseEntity<>(Map.of("data", true), HttpStatus.OK));

        when(postRepository.save(any(Post.class))).thenAnswer(invocation -> {
            Post p = invocation.getArgument(0);
            p.setId(1L);
            return p;
        });

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        PostResponse response = postService.createPost(request, 100L);

        assertNotNull(response);
        assertEquals(1L, response.id());
        assertEquals("First Post", response.title());
        assertEquals(100L, response.authorId());
        assertEquals(10L, response.communityId());

        verify(valueOperations).set(eq("post:1"), any(Post.class), eq(30L), eq(TimeUnit.MINUTES));
    }

    @Test
    @DisplayName("Create post throws NotCommunityMemberException when user is not a member")
    void testCreatePost_NotMember_Throws() {
        CreatePostRequest request = new CreatePostRequest("First Post", "Hello Reddit Clone!", 10L, "TEXT");

        when(restTemplate.exchange(contains("/is-member"), eq(HttpMethod.GET), any(HttpEntity.class), eq(Map.class)))
            .thenReturn(new ResponseEntity<>(Map.of("data", false), HttpStatus.OK));

        assertThrows(NotCommunityMemberException.class, () ->
            postService.createPost(request, 100L)
        );

        verify(postRepository, never()).save(any());
    }

    @Test
    @DisplayName("Get post returns from Redis cache when hit (cache-aside hit)")
    void testGetPost_CacheHit() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("post:1")).thenReturn(testPost);
        when(restTemplate.exchange(contains("/can-access"), eq(HttpMethod.GET), any(HttpEntity.class), eq(Map.class)))
            .thenReturn(new ResponseEntity<>(Map.of("canAccess", true), HttpStatus.OK));

        PostResponse response = postService.getPost(1L);

        assertNotNull(response);
        assertEquals(1L, response.id());
        assertEquals("First Post", response.title());
        verify(postRepository, never()).findById(any());
    }

    @Test
    @DisplayName("Get post queries MariaDB and populates Redis on cache miss (cache-aside miss)")
    void testGetPost_CacheMiss_PopulatesCache() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("post:1")).thenReturn(null);
        when(postRepository.findById(1L)).thenReturn(Optional.of(testPost));
        when(restTemplate.exchange(contains("/can-access"), eq(HttpMethod.GET), any(HttpEntity.class), eq(Map.class)))
            .thenReturn(new ResponseEntity<>(Map.of("canAccess", true), HttpStatus.OK));

        PostResponse response = postService.getPost(1L);

        assertNotNull(response);
        assertEquals(1L, response.id());
        verify(postRepository).findById(1L);
        verify(valueOperations).set(eq("post:1"), eq(testPost), eq(30L), eq(TimeUnit.MINUTES));
    }

    @Test
    @DisplayName("Get post throws NotCommunityMemberException when private community access is denied")
    void testGetPost_PrivateCommunity_Denied() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("post:1")).thenReturn(testPost);
        when(restTemplate.exchange(contains("/can-access"), eq(HttpMethod.GET), any(HttpEntity.class), eq(Map.class)))
            .thenReturn(new ResponseEntity<>(Map.of("canAccess", false), HttpStatus.OK));

        assertThrows(NotCommunityMemberException.class, () ->
            postService.getPost(1L, 999L)
        );
    }

    @Test
    @DisplayName("List posts by community throws NotCommunityMemberException when private community access is denied")
    void testListPosts_PrivateCommunity_Denied() {
        when(restTemplate.exchange(contains("/can-access"), eq(HttpMethod.GET), any(HttpEntity.class), eq(Map.class)))
            .thenReturn(new ResponseEntity<>(Map.of("canAccess", false), HttpStatus.OK));

        assertThrows(NotCommunityMemberException.class, () ->
            postService.listPostsByCommunity(10L, "new", PageRequest.of(0, 10), 999L)
        );
    }

    @Test
    @DisplayName("Update post updates MariaDB and invalidates Redis cache when called by author")
    void testUpdatePost_Success() {
        UpdatePostRequest request = new UpdatePostRequest("Updated Title", "Updated Body");

        when(postRepository.findById(1L)).thenReturn(Optional.of(testPost));
        when(postRepository.save(any(Post.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PostResponse response = postService.updatePost(1L, request, 100L);

        assertEquals("Updated Title", response.title());
        assertEquals("Updated Body", response.body());
        verify(redisTemplate).delete("post:1");
    }

    @Test
    @DisplayName("Update post throws UnauthorizedException when user is not author")
    void testUpdatePost_NotAuthor_Throws() {
        UpdatePostRequest request = new UpdatePostRequest("Updated Title", "Updated Body");
        when(postRepository.findById(1L)).thenReturn(Optional.of(testPost));

        assertThrows(UnauthorizedException.class, () ->
            postService.updatePost(1L, request, 999L)
        );
    }

    @Test
    @DisplayName("Delete post soft-deletes and invalidates Redis cache when called by author")
    void testDeletePost_Author_Success() {
        when(postRepository.findById(1L)).thenReturn(Optional.of(testPost));

        postService.deletePost(1L, 100L);

        assertTrue(testPost.getDeleted());
        verify(postRepository).save(testPost);
        verify(redisTemplate).delete("post:1");
    }

    @Test
    @DisplayName("Delete post soft-deletes when called by community moderator")
    void testDeletePost_Moderator_Success() {
        when(postRepository.findById(1L)).thenReturn(Optional.of(testPost));
        when(restTemplate.exchange(contains("/is-moderator"), eq(HttpMethod.GET), any(HttpEntity.class), eq(Map.class)))
            .thenReturn(new ResponseEntity<>(Map.of("data", true), HttpStatus.OK));

        postService.deletePost(1L, 200L); // 200 is moderator, not author 100

        assertTrue(testPost.getDeleted());
        verify(postRepository).save(testPost);
        verify(redisTemplate).delete("post:1");
    }

    @Test
    @DisplayName("Get user feed fetches posts from joined communities")
    void testGetUserFeed_Success() {
        Pageable pageable = PageRequest.of(0, 10);
        when(restTemplate.exchange(contains("/communities/user/"), eq(HttpMethod.GET), any(HttpEntity.class), eq(Map.class)))
            .thenReturn(new ResponseEntity<>(Map.of("data", List.of(10L, 20L)), HttpStatus.OK));

        when(postRepository.findByCommunitiesInFeedOrderByCreatedAtDesc(eq(List.of(10L, 20L)), eq(pageable)))
            .thenReturn(new PageImpl<>(List.of(testPost), pageable, 1));

        FeedResponse response = postService.getUserFeed(100L, "new", pageable);

        assertNotNull(response);
        assertEquals(1, response.posts().size());
        assertEquals("First Post", response.posts().get(0).title());
    }

    @Test
    @DisplayName("Get user feed returns empty feed when user is not member of any community")
    void testGetUserFeed_NoCommunities() {
        Pageable pageable = PageRequest.of(0, 10);
        when(restTemplate.exchange(contains("/communities/user/"), eq(HttpMethod.GET), any(HttpEntity.class), eq(Map.class)))
            .thenReturn(new ResponseEntity<>(Map.of("data", List.of()), HttpStatus.OK));

        FeedResponse response = postService.getUserFeed(100L, "new", pageable);

        assertNotNull(response);
        assertTrue(response.posts().isEmpty());
        assertEquals(0, response.totalElements());
    }

    @Test
    @DisplayName("Search posts returns matching posts")
    void testSearchPosts() {
        Pageable pageable = PageRequest.of(0, 10);
        when(postRepository.searchPosts(eq("First"), eq(pageable)))
            .thenReturn(new PageImpl<>(List.of(testPost), pageable, 1));
        when(restTemplate.exchange(contains("/can-access"), eq(HttpMethod.GET), any(HttpEntity.class), eq(Map.class)))
            .thenReturn(new ResponseEntity<>(Map.of("canAccess", true), HttpStatus.OK));

        Page<PostResponse> response = postService.searchPosts("First", pageable, 100L);

        assertNotNull(response);
        assertEquals(1, response.getContent().size());
        assertEquals("First Post", response.getContent().get(0).title());
    }
}
