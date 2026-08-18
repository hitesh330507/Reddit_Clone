package com.redditclone.community.repository;

import com.redditclone.community.entity.CommunityJoinRequest;
import com.redditclone.community.entity.CommunityJoinRequestStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CommunityJoinRequestRepository extends JpaRepository<CommunityJoinRequest, Long> {
    Page<CommunityJoinRequest> findByCommunityIdAndStatus(Long communityId, CommunityJoinRequestStatus status, Pageable pageable);

    Optional<CommunityJoinRequest> findByCommunityIdAndUserId(Long communityId, Long userId);

    boolean existsByCommunityIdAndUserIdAndStatus(Long communityId, Long userId, CommunityJoinRequestStatus status);

    long countByCommunityIdAndStatus(Long communityId, CommunityJoinRequestStatus status);

    void deleteByCommunityIdAndUserId(Long communityId, Long userId);
}
