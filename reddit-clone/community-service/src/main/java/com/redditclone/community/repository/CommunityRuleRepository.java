package com.redditclone.community.repository;

import com.redditclone.community.entity.CommunityRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CommunityRuleRepository extends JpaRepository<CommunityRule, Long> {
    List<CommunityRule> findByCommunityIdOrderByOrderIndexAsc(Long communityId);
}
