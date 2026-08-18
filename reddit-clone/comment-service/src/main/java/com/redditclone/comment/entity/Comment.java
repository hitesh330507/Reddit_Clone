package com.redditclone.comment.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Objects;

@Document(collection = "comments")
@CompoundIndexes({
    @CompoundIndex(name = "idx_post_parent_created", def = "{'postId': 1, 'parentId': 1, 'createdAt': -1}"),
    @CompoundIndex(name = "idx_post_parent_score", def = "{'postId': 1, 'parentId': 1, 'score': -1}"),
    @CompoundIndex(name = "idx_parent_created", def = "{'parentId': 1, 'createdAt': -1}"),
    @CompoundIndex(name = "idx_parent_score", def = "{'parentId': 1, 'score': -1}")
})
public class Comment {

    @Id
    private String id;

    @Indexed
    private Long postId;

    @Indexed
    private String parentId; // null for top-level comments

    private Long authorId;

    private String authorUsername;

    private String content;

    private long score = 0;

    private long replyCount = 0;

    private Instant createdAt = Instant.now();

    private Instant updatedAt = Instant.now();

    private boolean deleted = false;

    public Comment() {
    }

    public Comment(Long postId, String parentId, Long authorId, String content) {
        this(postId, parentId, authorId, null, content);
    }

    public Comment(Long postId, String parentId, Long authorId, String authorUsername, String content) {
        this.postId = postId;
        this.parentId = parentId;
        this.authorId = authorId;
        this.authorUsername = authorUsername;
        this.content = content;
        this.score = 0;
        this.replyCount = 0;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
        this.deleted = false;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public Long getPostId() {
        return postId;
    }

    public void setPostId(Long postId) {
        this.postId = postId;
    }

    public String getParentId() {
        return parentId;
    }

    public void setParentId(String parentId) {
        this.parentId = parentId;
    }

    public Long getAuthorId() {
        return authorId;
    }

    public void setAuthorId(Long authorId) {
        this.authorId = authorId;
    }

    public String getAuthorUsername() {
        return authorUsername;
    }

    public void setAuthorUsername(String authorUsername) {
        this.authorUsername = authorUsername;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public long getScore() {
        return score;
    }

    public void setScore(long score) {
        this.score = score;
    }

    public long getReplyCount() {
        return replyCount;
    }

    public void setReplyCount(long replyCount) {
        this.replyCount = replyCount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public boolean isDeleted() {
        return deleted;
    }

    public void setDeleted(boolean deleted) {
        this.deleted = deleted;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Comment comment = (Comment) o;
        return Objects.equals(id, comment.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
