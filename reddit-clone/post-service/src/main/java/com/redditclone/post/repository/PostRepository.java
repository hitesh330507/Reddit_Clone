
package com.redditclone.post.repository;

import com.redditclone.post.entity.Post;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PostRepository extends JpaRepository<Post, Long> {
    Page<Post> findByDeletedFalseOrderByCreatedAtDesc(Pageable pageable);

    Page<Post> findByDeletedFalseOrderByScoreDescCreatedAtDesc(Pageable pageable);

    Page<Post> findByCommunityIdAndDeletedFalseOrderByCreatedAtDesc(Long communityId, Pageable pageable);

    Page<Post> findByCommunityIdAndDeletedFalseOrderByScoreDescCreatedAtDesc(Long communityId, Pageable pageable);

    @Query("SELECT p FROM Post p WHERE p.communityId IN (:communityIds) AND p.deleted = false ORDER BY p.createdAt DESC")
    Page<Post> findByCommunitiesInFeedOrderByCreatedAtDesc(@Param("communityIds") List<Long> communityIds, Pageable pageable);

    @Query("SELECT p FROM Post p WHERE p.communityId IN (:communityIds) AND p.deleted = false ORDER BY p.score DESC, p.createdAt DESC")
    Page<Post> findByCommunitiesInFeedOrderByScoreDesc(@Param("communityIds") List<Long> communityIds, Pageable pageable);

    Page<Post> findByAuthorIdAndDeletedFalseOrderByCreatedAtDesc(Long authorId, Pageable pageable);

    @Query("SELECT p FROM Post p WHERE p.deleted = false AND (LOWER(p.title) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(p.body) LIKE LOWER(CONCAT('%', :query, '%'))) ORDER BY p.createdAt DESC")
    Page<Post> searchPosts(@Param("query") String query, Pageable pageable);
}
