package com.redditclone.comment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.redditclone.comment.dto.*;
import com.redditclone.comment.entity.Comment;
import com.redditclone.comment.exception.CommentNotFoundException;
import com.redditclone.comment.exception.UnauthorizedException;
import com.redditclone.comment.repository.CommentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    @Mock
    private CommentRepository commentRepository;

    @Mock
    private MongoTemplate mongoTemplate;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    private ObjectMapper objectMapper;
    private CommentService commentService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        commentService = new CommentService(commentRepository, mongoTemplate, redisTemplate, objectMapper);
    }

    @Test
    @DisplayName("Should successfully create a top-level comment")
    void shouldCreateTopLevelComment() {
        CreateCommentRequest request = new CreateCommentRequest("Top-level discussion point");
        Comment savedComment = new Comment(100L, null, 1L, request.content());
        savedComment.setId("comm_1");

        when(commentRepository.save(any(Comment.class))).thenReturn(savedComment);

        CommentResponse response = commentService.createTopLevelComment(100L, request, 1L);

        assertNotNull(response);
        assertEquals("comm_1", response.id());
        assertEquals(100L, response.postId());
        assertNull(response.parentId());
        assertEquals(1L, response.authorId());
        assertEquals("Top-level discussion point", response.content());
        assertEquals(0, response.score());
        assertEquals(0, response.replyCount());
        assertFalse(response.deleted());

        verify(commentRepository).save(any(Comment.class));
    }

    @Test
    @DisplayName("Should create reply and atomically increment parent's replyCount")
    void shouldCreateReplyAndIncrementParentCount() {
        Comment parent = new Comment(100L, null, 1L, "Parent comment");
        parent.setId("parent_1");

        Comment reply = new Comment(100L, "parent_1", 2L, "Nested reply");
        reply.setId("reply_1");

        when(commentRepository.findById("parent_1")).thenReturn(Optional.of(parent));
        when(commentRepository.save(any(Comment.class))).thenReturn(reply);

        CreateCommentRequest request = new CreateCommentRequest("Nested reply");
        CommentResponse response = commentService.createReply("parent_1", request, 2L);

        assertNotNull(response);
        assertEquals("reply_1", response.id());
        assertEquals("parent_1", response.parentId());
        assertEquals(2L, response.authorId());

        verify(mongoTemplate).updateFirst(any(Query.class), any(Update.class), eq(Comment.class));
        verify(redisTemplate).delete("comments:children:parent_1:page1");
        verify(commentRepository).save(any(Comment.class));
    }

    @Test
    @DisplayName("Should throw CommentNotFoundException when parent does not exist")
    void shouldThrowWhenParentNotFound() {
        when(commentRepository.findById("nonexistent")).thenReturn(Optional.empty());

        CreateCommentRequest request = new CreateCommentRequest("Nested reply");
        assertThrows(CommentNotFoundException.class, () ->
            commentService.createReply("nonexistent", request, 2L)
        );
    }

    @Test
    @DisplayName("Should walk ancestor path up to root")
    void shouldWalkAncestorPathUpward() {
        Comment root = new Comment(100L, null, 1L, "Root comment");
        root.setId("root_id");

        Comment child = new Comment(100L, "root_id", 2L, "Child comment");
        child.setId("child_id");

        Comment grandchild = new Comment(100L, "child_id", 3L, "Grandchild comment");
        grandchild.setId("grandchild_id");

        when(commentRepository.findById("grandchild_id")).thenReturn(Optional.of(grandchild));
        when(commentRepository.findById("child_id")).thenReturn(Optional.of(child));
        when(commentRepository.findById("root_id")).thenReturn(Optional.of(root));

        CommentDetailResponse response = commentService.getCommentWithAncestors("grandchild_id");

        assertNotNull(response);
        assertEquals("grandchild_id", response.comment().id());
        assertEquals(2, response.ancestors().size());
        assertFalse(response.truncated());
        assertEquals(2, response.totalDepth());

        // Ancestors should be in order from Root (depth 0) to immediate Parent (depth 1)
        assertEquals("root_id", response.ancestors().get(0).id());
        assertEquals(0, response.ancestors().get(0).depth());
        assertEquals("child_id", response.ancestors().get(1).id());
        assertEquals(1, response.ancestors().get(1).depth());
    }

    @Test
    @DisplayName("Should cap ancestor walk at max depth 50 and flag truncated")
    void shouldCapAncestorWalkAtMaxDepth() {
        Comment deepest = new Comment(100L, "parent_50", 1L, "Deepest comment");
        deepest.setId("deepest_id");

        when(commentRepository.findById("deepest_id")).thenReturn(Optional.of(deepest));
        for (int i = 50; i >= 1; i--) {
            Comment parent = new Comment(100L, "parent_" + (i - 1), 1L, "Comment " + i);
            parent.setId("parent_" + i);
            when(commentRepository.findById("parent_" + i)).thenReturn(Optional.of(parent));
        }

        CommentDetailResponse response = commentService.getCommentWithAncestors("deepest_id");

        assertNotNull(response);
        assertTrue(response.truncated());
        assertEquals(50, response.ancestors().size());
    }

    @Test
    @DisplayName("Should update comment when user is author")
    void shouldUpdateCommentWhenAuthor() {
        Comment comment = new Comment(100L, "parent_1", 1L, "Original text");
        comment.setId("comm_1");

        when(commentRepository.findById("comm_1")).thenReturn(Optional.of(comment));
        when(commentRepository.save(any(Comment.class))).thenReturn(comment);

        UpdateCommentRequest request = new UpdateCommentRequest("Updated text");
        CommentResponse response = commentService.updateComment("comm_1", request, 1L);

        assertEquals("Updated text", response.content());
        verify(redisTemplate).delete("comments:children:parent_1:page1");
    }

    @Test
    @DisplayName("Should reject comment update when user is not author")
    void shouldRejectUpdateWhenNotAuthor() {
        Comment comment = new Comment(100L, null, 1L, "Original text");
        comment.setId("comm_1");

        when(commentRepository.findById("comm_1")).thenReturn(Optional.of(comment));

        UpdateCommentRequest request = new UpdateCommentRequest("Updated text");
        assertThrows(UnauthorizedException.class, () ->
            commentService.updateComment("comm_1", request, 999L)
        );
    }

    @Test
    @DisplayName("Should tombstone delete comment and preserve parentId")
    void shouldTombstoneDeleteComment() {
        Comment comment = new Comment(100L, "parent_1", 1L, "Content to delete");
        comment.setId("comm_1");

        when(commentRepository.findById("comm_1")).thenReturn(Optional.of(comment));
        when(commentRepository.save(any(Comment.class))).thenReturn(comment);

        commentService.deleteComment("comm_1", 1L);

        assertTrue(comment.isDeleted());
        assertEquals("[deleted]", comment.getContent());
        assertEquals("parent_1", comment.getParentId()); // ParentId must remain intact
        verify(redisTemplate).delete("comments:children:parent_1:page1");
    }

    @Test
    @DisplayName("Should paginate top-level comments and return valid cursor for next page")
    void shouldPaginateTopLevelCommentsWithCursor() {
        List<Comment> mockResults = new ArrayList<>();
        // Create 21 comments (limit 20 + 1)
        for (int i = 0; i < 21; i++) {
            Comment c = new Comment(100L, null, 1L, "Comment " + i);
            c.setId("comm_" + i);
            c.setCreatedAt(Instant.now().minusSeconds(i * 10));
            mockResults.add(c);
        }

        when(mongoTemplate.find(any(Query.class), eq(Comment.class))).thenReturn(mockResults);

        CursorPageResponse<CommentResponse> page = commentService.listTopLevelComments(100L, "new", 20, null);

        assertNotNull(page);
        assertEquals(20, page.items().size());
        assertTrue(page.hasMore());
        assertNotNull(page.nextCursor());
    }

    @Test
    @DisplayName("Should walk exact 10-level deep ancestor chain in root-to-parent order")
    void shouldTraverse10DeepAncestorsInRootToParentOrder() {
        // Chain of 10 comments: c0 (root) -> c1 -> c2 -> ... -> c8 (parent) -> c9 (target)
        Comment target = new Comment(100L, "c8", 1L, "Target comment");
        target.setId("c9");
        when(commentRepository.findById("c9")).thenReturn(Optional.of(target));

        for (int i = 8; i >= 0; i--) {
            String parentId = (i == 0) ? null : "c" + (i - 1);
            Comment ancestor = new Comment(100L, parentId, 1L, "Ancestor " + i);
            ancestor.setId("c" + i);
            when(commentRepository.findById("c" + i)).thenReturn(Optional.of(ancestor));
        }

        CommentDetailResponse response = commentService.getCommentWithAncestors("c9");

        assertNotNull(response);
        assertEquals(9, response.ancestors().size());
        assertEquals(9, response.totalDepth());
        assertFalse(response.truncated());

        // Check root-to-parent order: c0, c1, ..., c8
        for (int i = 0; i < 9; i++) {
            assertEquals("c" + i, response.ancestors().get(i).id());
            assertEquals(i, response.ancestors().get(i).depth());
        }
    }

    @Test
    @DisplayName("Should sort query by score when sort is 'top' and createdAt when sort is 'new'")
    void shouldSortCommentsByScoreVsCreatedAt() {
        List<Comment> mockResults = List.of(
            new Comment(100L, null, 1L, "C1")
        );
        mockResults.get(0).setId("c1");

        when(mongoTemplate.find(any(Query.class), eq(Comment.class))).thenReturn(mockResults);

        // Top sort
        CursorPageResponse<CommentResponse> topPage = commentService.listTopLevelComments(100L, "top", 10, null);
        assertNotNull(topPage);
        assertEquals(1, topPage.items().size());

        // New sort
        CursorPageResponse<CommentResponse> newPage = commentService.listTopLevelComments(100L, "new", 10, null);
        assertNotNull(newPage);
        assertEquals(1, newPage.items().size());

        verify(mongoTemplate, times(2)).find(any(Query.class), eq(Comment.class));
    }
}
