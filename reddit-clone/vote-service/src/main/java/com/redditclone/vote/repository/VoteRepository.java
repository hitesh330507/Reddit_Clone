package com.redditclone.vote.repository;

import com.redditclone.vote.entity.Vote;
import com.redditclone.vote.entity.Vote.TargetType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface VoteRepository extends JpaRepository<Vote, Long> {

    Optional<Vote> findByUserIdAndTargetTypeAndTargetId(Long userId, TargetType targetType, String targetId);

    List<Vote> findByUserIdAndTargetTypeAndTargetIdIn(Long userId, TargetType targetType, Collection<String> targetIds);

    void deleteByUserIdAndTargetTypeAndTargetId(Long userId, TargetType targetType, String targetId);

    @Query("SELECT coalesce(sum(v.direction), 0) FROM Vote v WHERE v.targetType = :targetType AND v.targetId = :targetId")
    Long calculateScore(@Param("targetType") TargetType targetType, @Param("targetId") String targetId);
}
