import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterModule } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { CommunityService } from '../../services/community.service';
import { PostService } from '../../services/post.service';
import { VoteService } from '../../services/vote.service';
import { AuthService } from '../../services/auth.service';
import { Community } from '../../models/community.model';
import { Post } from '../../models/post.model';

@Component({
  selector: 'app-search-results',
  standalone: true,
  imports: [CommonModule, RouterModule, FormsModule],
  templateUrl: './search-results.component.html',
  styleUrls: ['./search-results.component.css']
})
export class SearchResultsComponent implements OnInit {
  query: string = '';
  activeTab: 'all' | 'posts' | 'communities' = 'all';

  communities: Community[] = [];
  posts: Post[] = [];
  joinedCommunityIds = new Set<number>();
  pendingCommunityIds = new Set<number>();

  isLoading = true;
  errorMessage: string | null = null;

  constructor(
    private route: ActivatedRoute,
    private communityService: CommunityService,
    private postService: PostService,
    private voteService: VoteService,
    public authService: AuthService
  ) {}

  ngOnInit(): void {
    this.route.queryParams.subscribe((params) => {
      this.query = params['q'] || '';
      if (this.query.trim()) {
        this.performSearch(this.query.trim());
      } else {
        this.isLoading = false;
        this.communities = [];
        this.posts = [];
      }
    });
  }

  setTab(tab: 'all' | 'posts' | 'communities'): void {
    this.activeTab = tab;
  }

  performSearch(query: string): void {
    this.isLoading = true;
    this.errorMessage = null;

    // Search communities
    this.communityService.searchCommunities(query, 0, 20).subscribe({
      next: (commPage) => {
        this.communities = commPage.content || [];
        this.checkUserMemberships();
      },
      error: () => {
        this.communities = [];
      }
    });

    // Search posts
    this.postService.searchPosts(query, 0, 30).subscribe({
      next: (postResp: any) => {
        this.posts = postResp.content || postResp.posts || [];
        this.isLoading = false;
        this.fetchVoteStatuses();
      },
      error: () => {
        this.posts = [];
        this.isLoading = false;
      }
    });
  }

  private checkUserMemberships(): void {
    const user = this.authService.currentUserValue;
    if (user) {
      this.communities.forEach((comm) => {
        if (comm.userRole === 'MEMBER' || comm.userRole === 'MODERATOR') {
          this.joinedCommunityIds.add(comm.id);
        }
        if (comm.hasPendingRequest) {
          this.pendingCommunityIds.add(comm.id);
        }
      });

      this.communityService.getUserCommunities(user.id).subscribe({
        next: (joinedIds: any[]) => {
          const ids = joinedIds.map((item) => (typeof item === 'number' ? item : item.id));
          ids.forEach((id) => this.joinedCommunityIds.add(id));
        },
        error: () => {}
      });
    }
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

  isJoined(communityId: number): boolean {
    return this.joinedCommunityIds.has(communityId);
  }

  isPending(communityId: number): boolean {
    return this.pendingCommunityIds.has(communityId);
  }

  toggleJoin(community: Community): void {
    if (!this.authService.currentUserValue) return;

    if (this.isJoined(community.id)) {
      this.communityService.leaveCommunity(community.id).subscribe({
        next: () => {
          this.joinedCommunityIds.delete(community.id);
          community.memberCount = Math.max(0, community.memberCount - 1);
        },
        error: () => {
          this.joinedCommunityIds.delete(community.id);
        }
      });
    } else if (this.isPending(community.id)) {
      this.communityService.cancelJoinRequest(community.id).subscribe({
        next: () => {
          this.pendingCommunityIds.delete(community.id);
        },
        error: () => {
          this.pendingCommunityIds.delete(community.id);
        }
      });
    } else {
      this.communityService.joinCommunity(community.id).subscribe({
        next: (resp) => {
          if (resp.joined) {
            this.joinedCommunityIds.add(community.id);
            this.pendingCommunityIds.delete(community.id);
            community.memberCount++;
          } else {
            this.pendingCommunityIds.add(community.id);
          }
        },
        error: () => {}
      });
    }
  }

  onVotePost(post: Post, direction: number): void {
    if (!this.authService.currentUserValue) return;

    this.voteService.castVote('POST', post.id.toString(), direction).subscribe({
      next: (resp) => {
        post.score = Number(resp.currentScore);
        post.userVote = resp.userVote;
      },
      error: () => {}
    });
  }

  formatCommunityName(name?: string, id?: number): string {
    if (name && name.trim().length > 0) {
      return name.startsWith('r/') ? name : `r/${name}`;
    }
    return id ? `r/community_${id}` : 'r/community';
  }

  isPostAuthor(post: Post): boolean {
    return !!(this.authService.currentUserValue && post.authorId === this.authService.currentUserValue.id);
  }

  deletePost(post: Post, event?: Event): void {
    if (event) {
      event.preventDefault();
      event.stopPropagation();
    }

    if (!confirm(`Are you sure you want to delete "${post.title}"? This cannot be undone.`)) {
      return;
    }

    this.postService.deletePost(post.id).subscribe({
      next: () => {
        this.posts = this.posts.filter((p) => p.id !== post.id);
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
