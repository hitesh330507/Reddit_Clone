import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { AuthService } from '../../services/auth.service';
import { PostService } from '../../services/post.service';
import { CommunityService } from '../../services/community.service';
import { VoteService } from '../../services/vote.service';
import { Post } from '../../models/post.model';
import { Community } from '../../models/community.model';

@Component({
  selector: 'app-feed',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './feed.component.html',
  styleUrls: ['./feed.component.css']
})
export class FeedComponent implements OnInit {
  posts: Post[] = [];
  communitiesMap: Map<number, Community> = new Map();
  isLoading = true;
  errorMessage: string | null = null;

  sort: 'new' | 'top' = 'new';
  page = 0;
  size = 10;
  totalPages = 0;
  totalElements = 0;
  isLastPage = false;

  constructor(
    public authService: AuthService,
    private postService: PostService,
    private communityService: CommunityService,
    private voteService: VoteService
  ) {}

  ngOnInit(): void {
    this.loadCommunitiesMap();
    this.loadFeed();
  }

  setSort(sort: 'new' | 'top'): void {
    if (this.sort !== sort) {
      this.sort = sort;
      this.page = 0;
      this.loadFeed();
    }
  }

  prevPage(): void {
    if (this.page > 0) {
      this.page--;
      this.loadFeed();
    }
  }

  nextPage(): void {
    if (!this.isLastPage) {
      this.page++;
      this.loadFeed();
    }
  }

  loadFeed(): void {
    this.isLoading = true;
    this.errorMessage = null;

    const user = this.authService.currentUserValue;
    if (user) {
      // User is logged in -> fetch personalized joined communities feed
      this.postService.getUserFeed(user.id, this.sort, this.page, this.size).subscribe({
        next: (resp) => {
          this.posts = resp.posts || [];
          this.totalPages = resp.totalPages;
          this.totalElements = resp.totalElements;
          this.isLastPage = resp.isLastPage;
          this.isLoading = false;
          this.fetchVoteStatuses();
        },
        error: (err) => {
          this.isLoading = false;
          this.errorMessage = 'Failed to load user feed.';
        }
      });
    } else {
      // Logged out -> fetch discovery / public community posts across all communities
      this.postService.getPublicFeed(this.sort, this.page, this.size).subscribe({
        next: (resp) => {
          this.posts = resp.posts || [];
          this.totalPages = resp.totalPages;
          this.totalElements = resp.totalElements;
          this.isLastPage = resp.isLastPage;
          this.isLoading = false;
          this.fetchVoteStatuses();
        },
        error: () => {
          this.posts = [];
          this.isLoading = false;
        }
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

  private loadCommunitiesMap(): void {
    this.communityService.listCommunities(0, 50).subscribe({
      next: (page) => {
        page.content.forEach((comm) => this.communitiesMap.set(comm.id, comm));
      },
      error: () => {}
    });
  }

  formatCommunityName(name?: string, id?: number): string {
    if (name && name.trim().length > 0) {
      return name.startsWith('r/') ? name : `r/${name}`;
    }
    const comm = id ? this.communitiesMap.get(id) : null;
    if (comm && comm.name) {
      return comm.name.startsWith('r/') ? comm.name : `r/${comm.name}`;
    }
    return id ? `r/community_${id}` : 'r/community';
  }

  getCommunityName(communityId: number): string {
    return this.formatCommunityName(undefined, communityId);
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
      const date = new Date(dateStr);
      return date.toLocaleDateString(undefined, {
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
