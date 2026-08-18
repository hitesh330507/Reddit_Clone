package com.redditclone.comment.repository;

import com.redditclone.comment.entity.Comment;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CommentRepository extends MongoRepository<Comment, String> {

    List<Comment> findByPostIdAndParentIdIsNull(Long postId);

    List<Comment> findByParentId(String parentId);

    long countByPostIdAndParentIdIsNull(Long postId);

    long countByParentId(String parentId);

    void deleteByPostId(Long postId);
}
