import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterModule } from '@angular/router';
import { CommunityService } from '../../services/community.service';
import { PostService } from '../../services/post.service';
import { VoteService } from '../../services/vote.service';
import { AuthService } from '../../services/auth.service';
import { Community, CommunityMember, CommunityRule, CommunityJoinRequest } from '../../models/community.model';
import { Post } from '../../models/post.model';

@Component({
  selector: 'app-community-detail',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './community-detail.component.html',
  styleUrls: ['./community-detail.component.css']
})
export class CommunityDetailComponent implements OnInit {
  communityId!: number;
  community: Community | null = null;
  rules: CommunityRule[] = [];
  posts: Post[] = [];
  isMember = false;
  isModerator = false;
  hasPendingRequest = false;
  isLoading = true;
  errorMessage: string | null = null;
  joinNotice: string | null = null;

  // Moderator tools state
  showModTools = false;
  activeModTab: 'members' | 'requests' = 'members';
  members: CommunityMember[] = [];
  isLoadingMembers = false;
  processingMemberUserId: number | null = null;
  modActionFeedback: string | null = null;

  pendingRequests: CommunityJoinRequest[] = [];
  isLoadingRequests = false;
  processingRequestId: number | null = null;

  sort: 'new' | 'top' = 'new';
  page = 0;
  size = 10;
  totalPages = 0;
  isLastPage = false;

  constructor(
    private route: ActivatedRoute,
    private communityService: CommunityService,
    private postService: PostService,
    private voteService: VoteService,
    public authService: AuthService
  ) {}

  ngOnInit(): void {
    this.route.params.subscribe((params) => {
      this.communityId = Number(params['id']);
      this.loadCommunity();
      this.loadRules();
    });
  }

  get canAccess(): boolean {
    if (!this.community) return false;
    if (this.community.visibility === 'PUBLIC') return true;
    return this.isMember || this.isModerator;
  }

  loadCommunity(): void {
    this.isLoading = true;
    this.communityService.getCommunity(this.communityId).subscribe({
      next: (comm) => {
        this.community = comm;
        this.isMember = comm.userRole === 'MEMBER' || comm.userRole === 'MODERATOR';
        this.isModerator = comm.userRole === 'MODERATOR';
        this.hasPendingRequest = !!comm.hasPendingRequest;
        this.isLoading = false;

        if (this.canAccess) {
          this.loadPosts();
        } else {
          this.posts = [];
        }

        if (this.isModerator) {
          this.loadPendingRequests();
        }
      },
      error: () => {
        this.isLoading = false;
        this.errorMessage = 'Community not found.';
      }
    });
  }

  loadRules(): void {
    this.communityService.getCommunityRules(this.communityId).subscribe({
      next: (rules) => {
        this.rules = rules;
      },
      error: () => {}
    });
  }

  loadPosts(): void {
    this.postService.listCommunityPosts(this.communityId, this.sort, this.page, this.size).subscribe({
      next: (resp: any) => {
        this.posts = resp.content || resp.posts || [];
        this.totalPages = resp.totalPages || (resp.posts ? resp.totalPages : 0);
        this.isLastPage = resp.last !== undefined ? resp.last : (resp.isLastPage !== undefined ? resp.isLastPage : true);
        this.fetchVoteStatuses();
      },
      error: () => {
        this.posts = [];
      }
    });
  }

  private fetchVoteStatuses(): void {
    if (!this.posts || this.posts.length === 0) return;
    const postIds = this.posts.map((p) => p.id.toString());
    this.voteService.getVoteStatus('POST', postIds).subscribe({
      next: (statuses) => {
        const map = new Map<string, { score: number; userVote: number }>();
        statuses.forEach((s) => map.set(s.targetId, { score: Number(s.score), userVote: s.userVote }));
        this.posts.forEach((post) => {
          const status = map.get(post.id.toString());
          if (status) {
            post.score = status.score;
            post.userVote = status.userVote;
          }
        });
      },
      error: () => {}
    });
  }

  onVotePost(post: Post, direction: number): void {
    if (!this.authService.currentUserValue || !this.canAccess) return;

    this.voteService.castVote('POST', post.id.toString(), direction).subscribe({
      next: (resp) => {
        post.score = Number(resp.currentScore);
        post.userVote = resp.userVote;
      },
      error: () => {}
    });
  }

  handleJoinClick(): void {
    if (!this.authService.currentUserValue || !this.community) {
      return;
    }

    this.joinNotice = null;

    if (this.isMember) {
      // If user is a MODERATOR, check sole moderator status and confirm
      if (this.isModerator) {
        const confirmed = confirm(
          `⚠️ You are a moderator of ${this.community.name}.\n\n` +
          `You cannot leave the community if you are the sole moderator. Make sure you appoint another moderator from 'Mod Tools > Members & Roles' before leaving.\n\n` +
          `Do you want to proceed?`
        );
        if (!confirmed) return;
      }

      // Leave community
      this.communityService.leaveCommunity(this.communityId).subscribe({
        next: () => {
          this.isMember = false;
          this.isModerator = false;
          this.showModTools = false;
          if (this.community) {
            this.community.memberCount = Math.max(0, this.community.memberCount - 1);
            this.community.userRole = null;
          }
          if (this.community?.visibility === 'PRIVATE') {
            this.posts = [];
          }
          this.joinNotice = 'You have left the community.';
        },
        error: (err) => {
          const msg = err.error?.message || 'Failed to leave community.';
          this.errorMessage = msg;
          setTimeout(() => this.errorMessage = null, 6000);
        }
      });
    } else if (this.hasPendingRequest) {
      // Cancel pending join request
      this.communityService.cancelJoinRequest(this.communityId).subscribe({
        next: () => {
          this.hasPendingRequest = false;
          this.joinNotice = 'Join request has been cancelled.';
        },
        error: () => {
          this.hasPendingRequest = false;
        }
      });
    } else {
      // Submit join or join request
      this.communityService.joinCommunity(this.communityId).subscribe({
        next: (resp) => {
          if (resp.joined) {
            this.isMember = true;
            this.hasPendingRequest = false;
            if (this.community) {
              this.community.memberCount++;
              this.community.userRole = 'MEMBER';
            }
            this.loadPosts();
          } else {
            this.hasPendingRequest = true;
            this.joinNotice = 'Join request submitted! A moderator must approve your request before you can access this subreddit.';
          }
        },
        error: (err) => {
          if (err.status === 400 && err.error?.message?.includes('already a member')) {
            this.isMember = true;
          }
        }
      });
    }
  }

  // Moderator actions
  toggleModTools(): void {
    this.showModTools = !this.showModTools;
    if (this.showModTools && this.isModerator) {
      if (this.activeModTab === 'members') {
        this.loadMembers();
      } else {
        this.loadPendingRequests();
      }
    }
  }

  setModTab(tab: 'members' | 'requests'): void {
    this.activeModTab = tab;
    this.modActionFeedback = null;
    if (tab === 'members') {
      this.loadMembers();
    } else {
      this.loadPendingRequests();
    }
  }

  loadMembers(): void {
    this.isLoadingMembers = true;
    this.communityService.listMembers(this.communityId, 0, 100).subscribe({
      next: (page) => {
        this.members = page.content || [];
        this.isLoadingMembers = false;
      },
      error: () => {
        this.isLoadingMembers = false;
      }
    });
  }

  makeModerator(member: CommunityMember): void {
    if (this.processingMemberUserId) return;
    this.processingMemberUserId = member.userId;
    this.modActionFeedback = null;

    this.communityService.addModerator(this.communityId, member.userId).subscribe({
      next: () => {
        this.processingMemberUserId = null;
        member.role = 'MODERATOR';
        this.modActionFeedback = `Promoted u/${member.username || ('user_' + member.userId)} to Moderator!`;
        setTimeout(() => this.modActionFeedback = null, 4000);
      },
      error: (err) => {
        this.processingMemberUserId = null;
        this.modActionFeedback = `Failed to promote: ${err.error?.message || 'Error occurred'}`;
      }
    });
  }

  removeModerator(member: CommunityMember): void {
    if (this.processingMemberUserId) return;
    this.processingMemberUserId = member.userId;
    this.modActionFeedback = null;

    this.communityService.removeModerator(this.communityId, member.userId).subscribe({
      next: () => {
        this.processingMemberUserId = null;
        member.role = 'MEMBER';
        this.modActionFeedback = `Removed moderator status from u/${member.username || ('user_' + member.userId)}.`;
        setTimeout(() => this.modActionFeedback = null, 4000);
      },
      error: (err) => {
        this.processingMemberUserId = null;
        this.modActionFeedback = `Failed to remove moderator: ${err.error?.message || 'Error occurred'}`;
      }
    });
  }

  kickMember(member: CommunityMember): void {
    if (this.processingMemberUserId) return;
    const confirmName = member.username || `user_${member.userId}`;
    if (!confirm(`Are you sure you want to remove u/${confirmName} from this community?`)) {
      return;
    }

    this.processingMemberUserId = member.userId;
    this.modActionFeedback = null;

    this.communityService.kickMember(this.communityId, member.userId).subscribe({
      next: () => {
        this.processingMemberUserId = null;
        this.members = this.members.filter((m) => m.userId !== member.userId);
        if (this.community) {
          this.community.memberCount = Math.max(0, this.community.memberCount - 1);
        }
        this.modActionFeedback = `Removed u/${confirmName} from the community.`;
        setTimeout(() => this.modActionFeedback = null, 4000);
      },
      error: (err) => {
        this.processingMemberUserId = null;
        this.modActionFeedback = `Failed to kick member: ${err.error?.message || 'Error occurred'}`;
      }
    });
  }

  loadPendingRequests(): void {
    this.isLoadingRequests = true;
    this.communityService.getJoinRequests(this.communityId, 0, 50).subscribe({
      next: (page) => {
        this.pendingRequests = page.content || [];
        this.isLoadingRequests = false;
        if (this.community) {
          this.community.pendingRequestCount = page.totalElements || this.pendingRequests.length;
        }
      },
      error: () => {
        this.isLoadingRequests = false;
      }
    });
  }

  approveRequest(req: CommunityJoinRequest): void {
    this.processingRequestId = req.id;
    this.communityService.approveJoinRequest(this.communityId, req.id).subscribe({
      next: () => {
        this.processingRequestId = null;
        this.pendingRequests = this.pendingRequests.filter((r) => r.id !== req.id);
        if (this.community) {
          this.community.memberCount++;
          this.community.pendingRequestCount = Math.max(0, (this.community.pendingRequestCount || 1) - 1);
        }
      },
      error: () => {
        this.processingRequestId = null;
      }
    });
  }

  rejectRequest(req: CommunityJoinRequest): void {
    this.processingRequestId = req.id;
    this.communityService.rejectJoinRequest(this.communityId, req.id).subscribe({
      next: () => {
        this.processingRequestId = null;
        this.pendingRequests = this.pendingRequests.filter((r) => r.id !== req.id);
        if (this.community) {
          this.community.pendingRequestCount = Math.max(0, (this.community.pendingRequestCount || 1) - 1);
        }
      },
      error: () => {
        this.processingRequestId = null;
      }
    });
  }

  setSort(sort: 'new' | 'top'): void {
    if (this.sort !== sort) {
      this.sort = sort;
      this.page = 0;
      if (this.canAccess) {
        this.loadPosts();
      }
    }
  }

  canDeletePost(post: Post): boolean {
    if (!this.authService.currentUserValue) return false;
    return post.authorId === this.authService.currentUserValue.id || this.isModerator;
  }

  isPostAuthor(post: Post): boolean {
    return !!(this.authService.currentUserValue && post.authorId === this.authService.currentUserValue.id);
  }

  deletePost(post: Post, event?: Event): void {
    if (event) {
      event.preventDefault();
      event.stopPropagation();
    }

    const isModAction = this.isModerator && !this.isPostAuthor(post);
    const confirmMsg = isModAction
      ? `🛡️ Moderator Action: Are you sure you want to take down "${post.title}"?`
      : `Are you sure you want to delete "${post.title}"? This cannot be undone.`;

    if (!confirm(confirmMsg)) return;

    this.postService.deletePost(post.id).subscribe({
      next: () => {
        this.posts = this.posts.filter((p) => p.id !== post.id);
        this.modActionFeedback = `Post "${post.title}" was ${isModAction ? 'taken down' : 'deleted'}.`;
        setTimeout(() => this.modActionFeedback = null, 4000);
      },
      error: (err) => {
        alert(err.error?.message || 'Failed to delete post.');
      }
    });
  }

  formatDate(dateStr: string): string {
    if (!dateStr) return '';
    try {
      return new Date(dateStr).toLocaleDateString(undefined, {
        month: 'short',
        day: 'numeric',
        hour: '2-digit',
        minute: '2-digit'
      });
    } catch {
      return dateStr;
    }
  }
}
