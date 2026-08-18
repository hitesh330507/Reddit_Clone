package com.redditclone.community.service;

import com.redditclone.community.dto.*;
import com.redditclone.community.entity.*;
import com.redditclone.community.exception.CommunityAlreadyExistsException;
import com.redditclone.community.exception.CommunityNotFoundException;
import com.redditclone.community.exception.NotAMemberException;
import com.redditclone.community.exception.UnauthorizedException;
import com.redditclone.community.repository.CommunityJoinRequestRepository;
import com.redditclone.community.repository.CommunityMemberRepository;
import com.redditclone.community.repository.CommunityRepository;
import com.redditclone.community.repository.CommunityRuleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class CommunityService {
    private static final Logger logger = LoggerFactory.getLogger(CommunityService.class);

    private final CommunityRepository communityRepository;
    private final CommunityMemberRepository memberRepository;
    private final CommunityRuleRepository ruleRepository;
    private final CommunityJoinRequestRepository joinRequestRepository;

    public CommunityService(
        CommunityRepository communityRepository,
        CommunityMemberRepository memberRepository,
        CommunityRuleRepository ruleRepository,
        CommunityJoinRequestRepository joinRequestRepository
    ) {
        this.communityRepository = communityRepository;
        this.memberRepository = memberRepository;
        this.ruleRepository = ruleRepository;
        this.joinRequestRepository = joinRequestRepository;
    }

    public CommunityResponse createCommunity(CreateCommunityRequest request, Long userId) {
        return createCommunity(request, userId, null);
    }

    public CommunityResponse createCommunity(CreateCommunityRequest request, Long userId, String username) {
        if (communityRepository.existsByName(request.name())) {
            throw new CommunityAlreadyExistsException("Community with name '" + request.name() + "' already exists");
        }

        Community community = new Community();
        community.setName(request.name());
        community.setDescription(request.description());
        community.setCreatedBy(userId);
        String visibility = (request.visibility() != null && !request.visibility().isBlank())
            ? request.visibility().trim().toUpperCase()
            : "PUBLIC";
        community.setVisibility(visibility);

        Community saved = communityRepository.save(community);
        logger.info("Community created: {} ({}) by user {} ({})", saved.getName(), saved.getVisibility(), userId, username);

        // Add creator as moderator
        CommunityMember creatorMember = new CommunityMember();
        creatorMember.setCommunityId(saved.getId());
        creatorMember.setUserId(userId);
        creatorMember.setUsername(username != null && !username.isBlank() ? username : "user_" + userId);
        creatorMember.setRole(CommunityMemberRole.MODERATOR);
        memberRepository.save(creatorMember);

        // Add initial rules if provided
        if (request.rules() != null && !request.rules().isEmpty()) {
            int index = 0;
            for (var ruleReq : request.rules()) {
                CommunityRule rule = new CommunityRule();
                rule.setCommunityId(saved.getId());
                rule.setTitle(ruleReq.title());
                rule.setDescription(ruleReq.description());
                rule.setOrderIndex(ruleReq.orderIndex() != null ? ruleReq.orderIndex() : index++);
                ruleRepository.save(rule);
            }
        }

        return toCommunityResponse(saved, userId);
    }

    @Transactional(readOnly = true)
    public CommunityResponse getCommunity(Long communityId, Long userId) {
        Community community = communityRepository.findById(communityId)
            .orElseThrow(() -> new CommunityNotFoundException("Community not found"));
        return toCommunityResponse(community, userId);
    }

    @Transactional(readOnly = true)
    public Page<CommunityResponse> listCommunities(Pageable pageable, Long userId) {
        return listCommunities(null, pageable, userId);
    }

    @Transactional(readOnly = true)
    public Page<CommunityResponse> listCommunities(String visibility, Pageable pageable, Long userId) {
        Page<Community> page;
        if (visibility != null && !visibility.isBlank() && !"ALL".equalsIgnoreCase(visibility)) {
            page = communityRepository.findByVisibility(visibility.trim().toUpperCase(), pageable);
        } else {
            page = communityRepository.findAll(pageable);
        }
        return page.map(community -> toCommunityResponse(community, userId));
    }

    @Transactional(readOnly = true)
    public Page<CommunityResponse> searchCommunities(String query, Pageable pageable, Long userId) {
        if (query == null || query.isBlank()) {
            return listCommunities(pageable, userId);
        }
        return communityRepository.searchCommunities(query.trim(), pageable)
            .map(community -> toCommunityResponse(community, userId));
    }

    public JoinCommunityResponse joinCommunity(Long communityId, Long userId, String username) {
        Community community = communityRepository.findById(communityId)
            .orElseThrow(() -> new CommunityNotFoundException("Community not found"));

        if (memberRepository.existsByCommunityIdAndUserId(communityId, userId)) {
            throw new IllegalArgumentException("User is already a member of this community");
        }

        String memberUsername = (username != null && !username.isBlank()) ? username : "user_" + userId;

        if ("PRIVATE".equalsIgnoreCase(community.getVisibility())) {
            Optional<CommunityJoinRequest> existingOpt = joinRequestRepository.findByCommunityIdAndUserId(communityId, userId);
            if (existingOpt.isPresent()) {
                CommunityJoinRequest req = existingOpt.get();
                if (req.getStatus() == CommunityJoinRequestStatus.PENDING) {
                    return new JoinCommunityResponse("PENDING", "Join request is already pending moderator approval", false, null);
                } else {
                    // Update previously approved/rejected request back to PENDING
                    req.setStatus(CommunityJoinRequestStatus.PENDING);
                    req.setUsername(memberUsername);
                    joinRequestRepository.save(req);
                    logger.info("Re-submitted join request for user {} ({}) in private community {}", userId, memberUsername, communityId);
                    return new JoinCommunityResponse("PENDING", "Join request submitted. Pending moderator approval.", false, null);
                }
            } else {
                CommunityJoinRequest req = new CommunityJoinRequest();
                req.setCommunityId(communityId);
                req.setUserId(userId);
                req.setUsername(memberUsername);
                req.setStatus(CommunityJoinRequestStatus.PENDING);
                joinRequestRepository.save(req);
                logger.info("Submitted join request for user {} ({}) in private community {}", userId, memberUsername, communityId);
                return new JoinCommunityResponse("PENDING", "Join request submitted. Pending moderator approval.", false, null);
            }
        }

        // PUBLIC community - join immediately
        CommunityMember member = new CommunityMember();
        member.setCommunityId(communityId);
        member.setUserId(userId);
        member.setUsername(memberUsername);
        member.setRole(CommunityMemberRole.MEMBER);
        memberRepository.save(member);

        // Delete any leftover join request if present
        joinRequestRepository.deleteByCommunityIdAndUserId(communityId, userId);

        logger.info("User {} ({}) joined public community {}", userId, memberUsername, communityId);
        return new JoinCommunityResponse("JOINED", "Successfully joined community", true, CommunityMemberRole.MEMBER.name());
    }

    public void cancelJoinRequest(Long communityId, Long userId) {
        Community community = communityRepository.findById(communityId)
            .orElseThrow(() -> new CommunityNotFoundException("Community not found"));

        joinRequestRepository.deleteByCommunityIdAndUserId(communityId, userId);
        logger.info("User {} cancelled join request for community {}", userId, communityId);
    }

    public void leaveCommunity(Long communityId, Long userId) {
        CommunityMember member = memberRepository.findByCommunityIdAndUserId(communityId, userId)
            .orElseThrow(() -> new NotAMemberException("User is not a member of this community"));

        boolean wasModerator = (member.getRole() == CommunityMemberRole.MODERATOR);

        if (wasModerator) {
            long modCount = memberRepository.countByCommunityIdAndRole(communityId, CommunityMemberRole.MODERATOR);

            // Reject leave if the user is the only moderator (modCount <= 1)
            if (modCount <= 1) {
                throw new IllegalArgumentException(
                    "You cannot leave the community as the sole moderator. Please appoint another moderator before leaving."
                );
            }
        }

        memberRepository.delete(member);
        joinRequestRepository.deleteByCommunityIdAndUserId(communityId, userId);

        logger.info("User {} left community {}", userId, communityId);
    }

    @Transactional(readOnly = true)
    public Page<CommunityJoinRequestResponse> listPendingJoinRequests(Long communityId, Long moderatorUserId, Pageable pageable) {
        Community community = communityRepository.findById(communityId)
            .orElseThrow(() -> new CommunityNotFoundException("Community not found"));

        if (!isModerator(communityId, moderatorUserId)) {
            throw new UnauthorizedException("Only moderators can view join requests");
        }

        return joinRequestRepository.findByCommunityIdAndStatus(communityId, CommunityJoinRequestStatus.PENDING, pageable)
            .map(req -> new CommunityJoinRequestResponse(
                req.getId(),
                req.getCommunityId(),
                req.getUserId(),
                req.getUsername(),
                req.getStatus().name(),
                req.getCreatedAt()
            ));
    }

    public void approveJoinRequest(Long communityId, Long requestId, Long moderatorUserId) {
        Community community = communityRepository.findById(communityId)
            .orElseThrow(() -> new CommunityNotFoundException("Community not found"));

        if (!isModerator(communityId, moderatorUserId)) {
            throw new UnauthorizedException("Only moderators can approve join requests");
        }

        CommunityJoinRequest req = joinRequestRepository.findById(requestId)
            .orElseThrow(() -> new IllegalArgumentException("Join request not found"));

        if (!req.getCommunityId().equals(communityId)) {
            throw new IllegalArgumentException("Join request does not belong to this community");
        }

        req.setStatus(CommunityJoinRequestStatus.APPROVED);
        joinRequestRepository.save(req);

        // Add user as community member if not already
        Optional<CommunityMember> existingMemberOpt = memberRepository.findByCommunityIdAndUserId(communityId, req.getUserId());
        if (existingMemberOpt.isEmpty()) {
            CommunityMember member = new CommunityMember();
            member.setCommunityId(communityId);
            member.setUserId(req.getUserId());
            member.setUsername(req.getUsername() != null && !req.getUsername().isBlank() ? req.getUsername() : "user_" + req.getUserId());
            member.setRole(CommunityMemberRole.MEMBER);
            memberRepository.save(member);
        } else {
            CommunityMember member = existingMemberOpt.get();
            if (req.getUsername() != null && !req.getUsername().isBlank()) {
                member.setUsername(req.getUsername());
                memberRepository.save(member);
            }
        }

        logger.info("Join request {} for user {} approved in community {} by moderator {}",
            requestId, req.getUserId(), communityId, moderatorUserId);
    }

    public void rejectJoinRequest(Long communityId, Long requestId, Long moderatorUserId) {
        Community community = communityRepository.findById(communityId)
            .orElseThrow(() -> new CommunityNotFoundException("Community not found"));

        if (!isModerator(communityId, moderatorUserId)) {
            throw new UnauthorizedException("Only moderators can reject join requests");
        }

        CommunityJoinRequest req = joinRequestRepository.findById(requestId)
            .orElseThrow(() -> new IllegalArgumentException("Join request not found"));

        if (!req.getCommunityId().equals(communityId)) {
            throw new IllegalArgumentException("Join request does not belong to this community");
        }

        req.setStatus(CommunityJoinRequestStatus.REJECTED);
        joinRequestRepository.save(req);

        logger.info("Join request {} for user {} rejected in community {} by moderator {}",
            requestId, req.getUserId(), communityId, moderatorUserId);
    }

    @Transactional(readOnly = true)
    public Page<CommunityMemberResponse> listMembers(Long communityId, Pageable pageable) {
        Community community = communityRepository.findById(communityId)
            .orElseThrow(() -> new CommunityNotFoundException("Community not found"));

        return memberRepository.findByCommunityIdOrderByRoleDescJoinedAtAsc(communityId, pageable)
            .map(member -> new CommunityMemberResponse(
                member.getId(),
                member.getUserId(),
                (member.getUsername() != null && !member.getUsername().isBlank()) ? member.getUsername() : "user_" + member.getUserId(),
                member.getRole().name(),
                member.getJoinedAt()
            ));
    }

    public void addModerator(Long communityId, Long requesterUserId, AddModeratorRequest request) {
        Community community = communityRepository.findById(communityId)
            .orElseThrow(() -> new CommunityNotFoundException("Community not found"));

        CommunityMember requester = memberRepository.findByCommunityIdAndUserId(communityId, requesterUserId)
            .orElseThrow(() -> new NotAMemberException("Requester is not a member"));

        if (requester.getRole() != CommunityMemberRole.MODERATOR) {
            throw new UnauthorizedException("Only moderators can add new moderators");
        }

        CommunityMember targetMember = memberRepository.findByCommunityIdAndUserId(communityId, request.userId())
            .orElseThrow(() -> new NotAMemberException("Target user is not a member of this community"));

        targetMember.setRole(CommunityMemberRole.MODERATOR);
        memberRepository.save(targetMember);

        logger.info("User {} promoted to moderator in community {} by {}", request.userId(), communityId, requesterUserId);
    }

    public void removeModerator(Long communityId, Long requesterUserId, Long targetUserId) {
        Community community = communityRepository.findById(communityId)
            .orElseThrow(() -> new CommunityNotFoundException("Community not found"));

        CommunityMember requester = memberRepository.findByCommunityIdAndUserId(communityId, requesterUserId)
            .orElseThrow(() -> new NotAMemberException("Requester is not a member"));

        if (requester.getRole() != CommunityMemberRole.MODERATOR) {
            throw new UnauthorizedException("Only moderators can remove moderators");
        }

        CommunityMember targetMember = memberRepository.findByCommunityIdAndUserId(communityId, targetUserId)
            .orElseThrow(() -> new NotAMemberException("Target user is not a member of this community"));

        if (targetMember.getRole() != CommunityMemberRole.MODERATOR) {
            throw new IllegalArgumentException("Target user is not a moderator");
        }

        long modCount = memberRepository.countByCommunityIdAndRole(communityId, CommunityMemberRole.MODERATOR);
        if (modCount <= 1) {
            throw new IllegalArgumentException("Cannot remove the sole moderator of the community");
        }

        targetMember.setRole(CommunityMemberRole.MEMBER);
        memberRepository.save(targetMember);

        logger.info("User {} demoted from moderator in community {} by {}", targetUserId, communityId, requesterUserId);
    }

    public void kickMember(Long communityId, Long requesterUserId, Long targetUserId) {
        Community community = communityRepository.findById(communityId)
            .orElseThrow(() -> new CommunityNotFoundException("Community not found"));

        CommunityMember requester = memberRepository.findByCommunityIdAndUserId(communityId, requesterUserId)
            .orElseThrow(() -> new NotAMemberException("Requester is not a member"));

        if (requester.getRole() != CommunityMemberRole.MODERATOR) {
            throw new UnauthorizedException("Only moderators can remove members");
        }

        if (requesterUserId.equals(targetUserId)) {
            throw new IllegalArgumentException("Moderators cannot kick themselves. Use leave community.");
        }

        CommunityMember targetMember = memberRepository.findByCommunityIdAndUserId(communityId, targetUserId)
            .orElseThrow(() -> new NotAMemberException("Target user is not a member of this community"));

        if (targetMember.getRole() == CommunityMemberRole.MODERATOR) {
            long modCount = memberRepository.countByCommunityIdAndRole(communityId, CommunityMemberRole.MODERATOR);
            if (modCount <= 1) {
                throw new IllegalArgumentException("Cannot kick the sole moderator of the community");
            }
        }

        memberRepository.delete(targetMember);
        joinRequestRepository.deleteByCommunityIdAndUserId(communityId, targetUserId);

        logger.info("User {} kicked from community {} by moderator {}", targetUserId, communityId, requesterUserId);
    }

    @Transactional(readOnly = true)
    public List<CommunityRuleResponse> getRules(Long communityId) {
        Community community = communityRepository.findById(communityId)
            .orElseThrow(() -> new CommunityNotFoundException("Community not found"));

        return ruleRepository.findByCommunityIdOrderByOrderIndexAsc(communityId)
            .stream()
            .map(rule -> new CommunityRuleResponse(
                rule.getId(),
                rule.getTitle(),
                rule.getDescription(),
                rule.getOrderIndex()
            ))
            .toList();
    }

    @Transactional(readOnly = true)
    public boolean isMember(Long communityId, Long userId) {
        if (userId == null || userId == 0L) {
            return false;
        }
        return memberRepository.existsByCommunityIdAndUserId(communityId, userId);
    }

    @Transactional(readOnly = true)
    public boolean isModerator(Long communityId, Long userId) {
        if (userId == null || userId == 0L) {
            return false;
        }
        return memberRepository.findByCommunityIdAndUserId(communityId, userId)
            .map(member -> member.getRole() == CommunityMemberRole.MODERATOR)
            .orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean canAccessCommunity(Long communityId, Long userId) {
        Community community = communityRepository.findById(communityId)
            .orElseThrow(() -> new CommunityNotFoundException("Community not found"));

        if (!"PRIVATE".equalsIgnoreCase(community.getVisibility())) {
            return true;
        }

        return isMember(communityId, userId);
    }

    @Transactional(readOnly = true)
    public CommunityAccessResponse getAccessInfo(Long communityId, Long userId) {
        Community community = communityRepository.findById(communityId)
            .orElseThrow(() -> new CommunityNotFoundException("Community not found"));

        boolean member = isMember(communityId, userId);
        boolean mod = isModerator(communityId, userId);
        boolean canAccess = !"PRIVATE".equalsIgnoreCase(community.getVisibility()) || member;

        return new CommunityAccessResponse(
            canAccess,
            member,
            mod,
            community.getVisibility()
        );
    }

    @Transactional(readOnly = true)
    public List<Long> getUserCommunityIds(Long userId) {
        return memberRepository.findByUserId(userId)
            .stream()
            .map(CommunityMember::getCommunityId)
            .toList();
    }

    private CommunityResponse toCommunityResponse(Community community, Long userId) {
        long memberCount = memberRepository.countByCommunityId(community.getId());
        String userRole = null;
        boolean hasPending = false;
        long pendingCount = 0L;

        if (userId != null && userId > 0) {
            userRole = memberRepository.findByCommunityIdAndUserId(community.getId(), userId)
                .map(member -> member.getRole().name())
                .orElse(null);

            if (userRole == null) {
                hasPending = joinRequestRepository.existsByCommunityIdAndUserIdAndStatus(
                    community.getId(), userId, CommunityJoinRequestStatus.PENDING
                );
            } else if ("MODERATOR".equals(userRole)) {
                pendingCount = joinRequestRepository.countByCommunityIdAndStatus(
                    community.getId(), CommunityJoinRequestStatus.PENDING
                );
            }
        }

        return new CommunityResponse(
            community.getId(),
            community.getName(),
            community.getDescription(),
            community.getCreatedBy(),
            community.getVisibility(),
            memberCount,
            userRole,
            hasPending,
            pendingCount,
            community.getCreatedAt()
        );
    }
}
