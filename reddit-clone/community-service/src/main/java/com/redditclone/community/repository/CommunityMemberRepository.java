package com.redditclone.community.repository;

import com.redditclone.community.entity.CommunityMember;
import com.redditclone.community.entity.CommunityMemberRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CommunityMemberRepository extends JpaRepository<CommunityMember, Long> {
    Optional<CommunityMember> findByCommunityIdAndUserId(Long communityId, Long userId);
    Page<CommunityMember> findByCommunityId(Long communityId, Pageable pageable);
    Page<CommunityMember> findByCommunityIdOrderByRoleDescJoinedAtAsc(Long communityId, Pageable pageable);
    boolean existsByCommunityIdAndUserId(Long communityId, Long userId);
    long countByCommunityId(Long communityId);
    long countByCommunityIdAndRole(Long communityId, CommunityMemberRole role);
    Optional<CommunityMember> findFirstByCommunityIdAndUserIdNotOrderByJoinedAtAsc(Long communityId, Long userId);
    Optional<CommunityMember> findFirstByCommunityIdOrderByJoinedAtAsc(Long communityId);
    List<CommunityMember> findByUserId(Long userId);
}
