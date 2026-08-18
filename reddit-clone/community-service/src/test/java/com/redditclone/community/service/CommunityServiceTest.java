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

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CommunityServiceTest {

    @Mock
    private CommunityRepository communityRepository;

    @Mock
    private CommunityMemberRepository memberRepository;

    @Mock
    private CommunityRuleRepository ruleRepository;

    @Mock
    private CommunityJoinRequestRepository joinRequestRepository;

    @InjectMocks
    private CommunityService communityService;

    private Community testCommunity;
    private Community privateCommunity;

    @BeforeEach
    void setUp() {
        testCommunity = new Community();
        testCommunity.setId(1L);
        testCommunity.setName("r/technology");
        testCommunity.setDescription("All about technology");
        testCommunity.setCreatedBy(100L);
        testCommunity.setVisibility("PUBLIC");
        testCommunity.setCreatedAt(Instant.now());
        testCommunity.setUpdatedAt(Instant.now());

        privateCommunity = new Community();
        privateCommunity.setId(2L);
        privateCommunity.setName("r/secret");
        privateCommunity.setDescription("Secret discussions");
        privateCommunity.setCreatedBy(100L);
        privateCommunity.setVisibility("PRIVATE");
        privateCommunity.setCreatedAt(Instant.now());
        privateCommunity.setUpdatedAt(Instant.now());
    }

    @Test
    @DisplayName("Create community successfully and creator becomes first moderator")
    void testCreateCommunity_Success() {
        CreateCommunityRequest request = new CreateCommunityRequest(
            "r/technology",
            "All about technology",
            List.of(new CreateRuleRequest("Be nice", "Follow standard etiquette", 0))
        );

        when(communityRepository.existsByName("r/technology")).thenReturn(false);
        when(communityRepository.save(any(Community.class))).thenAnswer(invocation -> {
            Community c = invocation.getArgument(0);
            c.setId(1L);
            return c;
        });
        when(memberRepository.countByCommunityId(1L)).thenReturn(1L);
        when(memberRepository.findByCommunityIdAndUserId(1L, 100L)).thenReturn(
            Optional.of(createMember(1L, 100L, CommunityMemberRole.MODERATOR))
        );

        CommunityResponse response = communityService.createCommunity(request, 100L);

        assertNotNull(response);
        assertEquals("r/technology", response.name());
        assertEquals("MODERATOR", response.userRole());
        verify(memberRepository).save(argThat(m -> m.getRole() == CommunityMemberRole.MODERATOR && m.getUserId().equals(100L)));
        verify(ruleRepository).save(argThat(r -> r.getTitle().equals("Be nice")));
    }

    @Test
    @DisplayName("Create private community sets visibility to PRIVATE")
    void testCreatePrivateCommunity_Success() {
        CreateCommunityRequest request = new CreateCommunityRequest(
            "r/secret",
            "Secret room",
            "PRIVATE",
            null
        );

        when(communityRepository.existsByName("r/secret")).thenReturn(false);
        when(communityRepository.save(any(Community.class))).thenAnswer(invocation -> {
            Community c = invocation.getArgument(0);
            c.setId(2L);
            return c;
        });
        when(memberRepository.countByCommunityId(2L)).thenReturn(1L);
        when(memberRepository.findByCommunityIdAndUserId(2L, 100L)).thenReturn(
            Optional.of(createMember(2L, 100L, CommunityMemberRole.MODERATOR))
        );

        CommunityResponse response = communityService.createCommunity(request, 100L);

        assertNotNull(response);
        assertEquals("PRIVATE", response.visibility());
        verify(communityRepository).save(argThat(c -> "PRIVATE".equals(c.getVisibility())));
    }

    @Test
    @DisplayName("Create community fails if name already taken")
    void testCreateCommunity_AlreadyExists() {
        CreateCommunityRequest request = new CreateCommunityRequest("r/technology", "Desc", null);
        when(communityRepository.existsByName("r/technology")).thenReturn(true);

        assertThrows(CommunityAlreadyExistsException.class, () ->
            communityService.createCommunity(request, 100L)
        );
    }

    @Test
    @DisplayName("Get community details returns role if user is member")
    void testGetCommunity_Found() {
        when(communityRepository.findById(1L)).thenReturn(Optional.of(testCommunity));
        when(memberRepository.countByCommunityId(1L)).thenReturn(5L);
        when(memberRepository.findByCommunityIdAndUserId(1L, 100L)).thenReturn(
            Optional.of(createMember(1L, 100L, CommunityMemberRole.MEMBER))
        );

        CommunityResponse response = communityService.getCommunity(1L, 100L);

        assertEquals(1L, response.id());
        assertEquals("MEMBER", response.userRole());
        assertEquals(5L, response.memberCount());
    }

    @Test
    @DisplayName("Join public community creates new member record immediately")
    void testJoinPublicCommunity_Success() {
        when(communityRepository.findById(1L)).thenReturn(Optional.of(testCommunity));
        when(memberRepository.existsByCommunityIdAndUserId(1L, 200L)).thenReturn(false);

        JoinCommunityResponse response = communityService.joinCommunity(1L, 200L, "john_doe");

        assertTrue(response.joined());
        assertEquals("JOINED", response.status());
        verify(memberRepository).save(argThat(m -> m.getUserId().equals(200L) && m.getRole() == CommunityMemberRole.MEMBER));
    }

    @Test
    @DisplayName("Join private community submits a join request with PENDING status")
    void testJoinPrivateCommunity_SubmitsRequest() {
        when(communityRepository.findById(2L)).thenReturn(Optional.of(privateCommunity));
        when(memberRepository.existsByCommunityIdAndUserId(2L, 200L)).thenReturn(false);
        when(joinRequestRepository.findByCommunityIdAndUserId(2L, 200L)).thenReturn(Optional.empty());

        JoinCommunityResponse response = communityService.joinCommunity(2L, 200L, "john_doe");

        assertFalse(response.joined());
        assertEquals("PENDING", response.status());
        verify(joinRequestRepository).save(argThat(req ->
            req.getCommunityId().equals(2L) &&
            req.getUserId().equals(200L) &&
            req.getStatus() == CommunityJoinRequestStatus.PENDING
        ));
        verify(memberRepository, never()).save(any());
    }

    @Test
    @DisplayName("Join community throws if already member")
    void testJoinCommunity_AlreadyMember() {
        when(communityRepository.findById(1L)).thenReturn(Optional.of(testCommunity));
        when(memberRepository.existsByCommunityIdAndUserId(1L, 200L)).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> communityService.joinCommunity(1L, 200L, "john"));
    }

    @Test
    @DisplayName("Moderator can list pending join requests")
    void testListPendingJoinRequests_Moderator() {
        when(communityRepository.findById(2L)).thenReturn(Optional.of(privateCommunity));
        when(memberRepository.findByCommunityIdAndUserId(2L, 100L)).thenReturn(
            Optional.of(createMember(2L, 100L, CommunityMemberRole.MODERATOR))
        );

        CommunityJoinRequest req = new CommunityJoinRequest();
        req.setId(10L);
        req.setCommunityId(2L);
        req.setUserId(200L);
        req.setUsername("alice");
        req.setStatus(CommunityJoinRequestStatus.PENDING);
        req.setCreatedAt(Instant.now());

        Pageable pageable = PageRequest.of(0, 10);
        when(joinRequestRepository.findByCommunityIdAndStatus(2L, CommunityJoinRequestStatus.PENDING, pageable))
            .thenReturn(new PageImpl<>(List.of(req)));

        Page<CommunityJoinRequestResponse> requests = communityService.listPendingJoinRequests(2L, 100L, pageable);

        assertEquals(1, requests.getTotalElements());
        assertEquals("alice", requests.getContent().get(0).username());
    }

    @Test
    @DisplayName("Non-moderator cannot list pending join requests")
    void testListPendingJoinRequests_NonModeratorThrows() {
        when(communityRepository.findById(2L)).thenReturn(Optional.of(privateCommunity));
        when(memberRepository.findByCommunityIdAndUserId(2L, 300L)).thenReturn(
            Optional.of(createMember(2L, 300L, CommunityMemberRole.MEMBER))
        );

        assertThrows(UnauthorizedException.class, () ->
            communityService.listPendingJoinRequests(2L, 300L, PageRequest.of(0, 10))
        );
    }

    @Test
    @DisplayName("Moderator approving join request adds user as member and updates status to APPROVED")
    void testApproveJoinRequest_Success() {
        when(communityRepository.findById(2L)).thenReturn(Optional.of(privateCommunity));
        when(memberRepository.findByCommunityIdAndUserId(2L, 100L)).thenReturn(
            Optional.of(createMember(2L, 100L, CommunityMemberRole.MODERATOR))
        );

        CommunityJoinRequest req = new CommunityJoinRequest();
        req.setId(10L);
        req.setCommunityId(2L);
        req.setUserId(200L);
        req.setUsername("alice");
        req.setStatus(CommunityJoinRequestStatus.PENDING);

        when(joinRequestRepository.findById(10L)).thenReturn(Optional.of(req));
        when(memberRepository.findByCommunityIdAndUserId(2L, 200L)).thenReturn(Optional.empty());

        communityService.approveJoinRequest(2L, 10L, 100L);

        assertEquals(CommunityJoinRequestStatus.APPROVED, req.getStatus());
        verify(joinRequestRepository).save(req);
        verify(memberRepository).save(argThat(m -> m.getCommunityId().equals(2L) && m.getUserId().equals(200L) && m.getRole() == CommunityMemberRole.MEMBER));
    }

    @Test
    @DisplayName("Moderator rejecting join request updates status to REJECTED")
    void testRejectJoinRequest_Success() {
        when(communityRepository.findById(2L)).thenReturn(Optional.of(privateCommunity));
        when(memberRepository.findByCommunityIdAndUserId(2L, 100L)).thenReturn(
            Optional.of(createMember(2L, 100L, CommunityMemberRole.MODERATOR))
        );

        CommunityJoinRequest req = new CommunityJoinRequest();
        req.setId(10L);
        req.setCommunityId(2L);
        req.setUserId(200L);
        req.setStatus(CommunityJoinRequestStatus.PENDING);

        when(joinRequestRepository.findById(10L)).thenReturn(Optional.of(req));

        communityService.rejectJoinRequest(2L, 10L, 100L);

        assertEquals(CommunityJoinRequestStatus.REJECTED, req.getStatus());
        verify(joinRequestRepository).save(req);
        verify(memberRepository, never()).save(any());
    }

    @Test
    @DisplayName("canAccessCommunity returns true for public community and checks membership for private")
    void testCanAccessCommunity() {
        when(communityRepository.findById(1L)).thenReturn(Optional.of(testCommunity));
        when(communityRepository.findById(2L)).thenReturn(Optional.of(privateCommunity));
        when(memberRepository.existsByCommunityIdAndUserId(2L, 200L)).thenReturn(true);
        when(memberRepository.existsByCommunityIdAndUserId(2L, 300L)).thenReturn(false);

        // Public community: accessible to anyone
        assertTrue(communityService.canAccessCommunity(1L, 0L));
        assertTrue(communityService.canAccessCommunity(1L, 300L));

        // Private community: accessible to members, denied for non-members / guests
        assertTrue(communityService.canAccessCommunity(2L, 200L));
        assertFalse(communityService.canAccessCommunity(2L, 300L));
        assertFalse(communityService.canAccessCommunity(2L, 0L));
    }

    @Test
    @DisplayName("Leave community succeeds when user is regular member or co-moderator")
    void testLeaveCommunity_Success() {
        CommunityMember modMember = createMember(1L, 200L, CommunityMemberRole.MODERATOR);

        when(memberRepository.findByCommunityIdAndUserId(1L, 200L)).thenReturn(Optional.of(modMember));
        when(memberRepository.countByCommunityIdAndRole(1L, CommunityMemberRole.MODERATOR)).thenReturn(2L);

        communityService.leaveCommunity(1L, 200L);

        verify(memberRepository).delete(modMember);
    }

    @Test
    @DisplayName("Leave community throws error if user is sole moderator (modCount <= 1)")
    void testLeaveCommunity_SoleModeratorThrows() {
        CommunityMember modMember = createMember(1L, 200L, CommunityMemberRole.MODERATOR);

        when(memberRepository.findByCommunityIdAndUserId(1L, 200L)).thenReturn(Optional.of(modMember));
        when(memberRepository.countByCommunityIdAndRole(1L, CommunityMemberRole.MODERATOR)).thenReturn(1L);

        assertThrows(IllegalArgumentException.class, () ->
            communityService.leaveCommunity(1L, 200L)
        );
    }

    @Test
    @DisplayName("Add moderator succeeds when requester is moderator")
    void testAddModerator_Success() {
        CommunityMember requester = createMember(1L, 100L, CommunityMemberRole.MODERATOR);
        CommunityMember target = createMember(1L, 200L, CommunityMemberRole.MEMBER);

        when(communityRepository.findById(1L)).thenReturn(Optional.of(testCommunity));
        when(memberRepository.findByCommunityIdAndUserId(1L, 100L)).thenReturn(Optional.of(requester));
        when(memberRepository.findByCommunityIdAndUserId(1L, 200L)).thenReturn(Optional.of(target));

        communityService.addModerator(1L, 100L, new AddModeratorRequest(200L));

        assertEquals(CommunityMemberRole.MODERATOR, target.getRole());
        verify(memberRepository).save(target);
    }

    @Test
    @DisplayName("Remove moderator demotes co-moderator when multiple mods exist")
    void testRemoveModerator_Success() {
        CommunityMember requester = createMember(1L, 100L, CommunityMemberRole.MODERATOR);
        CommunityMember target = createMember(1L, 200L, CommunityMemberRole.MODERATOR);

        when(communityRepository.findById(1L)).thenReturn(Optional.of(testCommunity));
        when(memberRepository.findByCommunityIdAndUserId(1L, 100L)).thenReturn(Optional.of(requester));
        when(memberRepository.findByCommunityIdAndUserId(1L, 200L)).thenReturn(Optional.of(target));
        when(memberRepository.countByCommunityIdAndRole(1L, CommunityMemberRole.MODERATOR)).thenReturn(2L);

        communityService.removeModerator(1L, 100L, 200L);

        assertEquals(CommunityMemberRole.MEMBER, target.getRole());
        verify(memberRepository).save(target);
    }

    @Test
    @DisplayName("Kick member removes user from community")
    void testKickMember_Success() {
        CommunityMember requester = createMember(1L, 100L, CommunityMemberRole.MODERATOR);
        CommunityMember target = createMember(1L, 200L, CommunityMemberRole.MEMBER);

        when(communityRepository.findById(1L)).thenReturn(Optional.of(testCommunity));
        when(memberRepository.findByCommunityIdAndUserId(1L, 100L)).thenReturn(Optional.of(requester));
        when(memberRepository.findByCommunityIdAndUserId(1L, 200L)).thenReturn(Optional.of(target));

        communityService.kickMember(1L, 100L, 200L);

        verify(memberRepository).delete(target);
    }

    @Test
    @DisplayName("Add moderator throws 403 Unauthorized when requester is regular member")
    void testAddModerator_NonModeratorThrows() {
        CommunityMember requester = createMember(1L, 300L, CommunityMemberRole.MEMBER);

        when(communityRepository.findById(1L)).thenReturn(Optional.of(testCommunity));
        when(memberRepository.findByCommunityIdAndUserId(1L, 300L)).thenReturn(Optional.of(requester));

        assertThrows(UnauthorizedException.class, () ->
            communityService.addModerator(1L, 300L, new AddModeratorRequest(200L))
        );
    }

    @Test
    @DisplayName("Get rules returns ordered list")
    void testGetRules() {
        CommunityRule rule1 = new CommunityRule();
        rule1.setId(10L);
        rule1.setCommunityId(1L);
        rule1.setTitle("Rule 1");
        rule1.setDescription("Desc 1");
        rule1.setOrderIndex(0);

        when(communityRepository.findById(1L)).thenReturn(Optional.of(testCommunity));
        when(ruleRepository.findByCommunityIdOrderByOrderIndexAsc(1L)).thenReturn(List.of(rule1));

        List<CommunityRuleResponse> rules = communityService.getRules(1L);

        assertEquals(1, rules.size());
        assertEquals("Rule 1", rules.get(0).title());
    }

    @Test
    @DisplayName("List communities with and without visibility filter")
    void testListCommunities() {
        Pageable pageable = PageRequest.of(0, 10);
        when(communityRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(testCommunity, privateCommunity)));
        when(communityRepository.findByVisibility("PRIVATE", pageable)).thenReturn(new PageImpl<>(List.of(privateCommunity)));

        Page<CommunityResponse> all = communityService.listCommunities(pageable, 100L);
        assertEquals(2, all.getTotalElements());

        Page<CommunityResponse> priv = communityService.listCommunities("PRIVATE", pageable, 100L);
        assertEquals(1, priv.getTotalElements());
        assertEquals("PRIVATE", priv.getContent().get(0).visibility());
    }

    private CommunityMember createMember(Long communityId, Long userId, CommunityMemberRole role) {
        CommunityMember member = new CommunityMember();
        member.setId(10L);
        member.setCommunityId(communityId);
        member.setUserId(userId);
        member.setRole(role);
        member.setJoinedAt(Instant.now());
        return member;
    }
}
