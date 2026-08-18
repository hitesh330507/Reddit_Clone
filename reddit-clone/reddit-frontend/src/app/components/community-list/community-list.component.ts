import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { CommunityService } from '../../services/community.service';
import { AuthService } from '../../services/auth.service';
import { Community } from '../../models/community.model';

@Component({
  selector: 'app-community-list',
  standalone: true,
  imports: [CommonModule, RouterModule, FormsModule],
  templateUrl: './community-list.component.html',
  styleUrls: ['./community-list.component.css']
})
export class CommunityListComponent implements OnInit {
  communities: Community[] = [];
  joinedCommunityIds = new Set<number>();
  pendingCommunityIds = new Set<number>();
  isLoading = true;
  errorMessage: string | null = null;

  currentFilter: 'ALL' | 'PUBLIC' | 'PRIVATE' = 'ALL';
  searchQuery: string = '';

  page = 0;
  size = 50;
  totalPages = 0;
  totalElements = 0;
  isLastPage = false;

  constructor(
    private communityService: CommunityService,
    public authService: AuthService
  ) {}

  ngOnInit(): void {
    this.loadCommunities();
  }

  get displayedCommunities(): Community[] {
    if (!this.searchQuery.trim()) {
      return this.communities;
    }
    const q = this.searchQuery.toLowerCase().trim();
    return this.communities.filter(c =>
      c.name.toLowerCase().includes(q) || (c.description && c.description.toLowerCase().includes(q))
    );
  }

  setFilter(filter: 'ALL' | 'PUBLIC' | 'PRIVATE'): void {
    if (this.currentFilter !== filter) {
      this.currentFilter = filter;
      this.page = 0;
      this.loadCommunities();
    }
  }

  onSearchChange(): void {
    // Client-side filtering on current result page
  }

  prevPage(): void {
    if (this.page > 0) {
      this.page--;
      this.loadCommunities();
    }
  }

  nextPage(): void {
    if (!this.isLastPage && this.page + 1 < this.totalPages) {
      this.page++;
      this.loadCommunities();
    }
  }

  loadCommunities(): void {
    this.isLoading = true;
    this.errorMessage = null;
    this.communityService.listCommunities(this.page, this.size, this.currentFilter).subscribe({
      next: (page) => {
        this.communities = page.content || [];
        this.totalPages = page.totalPages;
        this.totalElements = page.totalElements;
        this.isLastPage = page.last;
        this.isLoading = false;

        // If user logged in, determine joined communities & pending requests
        const user = this.authService.currentUserValue;
        if (user) {
          this.communities.forEach(comm => {
            if (comm.userRole === 'MEMBER' || comm.userRole === 'MODERATOR') {
              this.joinedCommunityIds.add(comm.id);
            }
            if (comm.hasPendingRequest) {
              this.pendingCommunityIds.add(comm.id);
            }
          });

          this.communityService.getUserCommunities(user.id).subscribe({
            next: (joinedIds: any[]) => {
              const ids = joinedIds.map(item => typeof item === 'number' ? item : item.id);
              ids.forEach(id => this.joinedCommunityIds.add(id));
            },
            error: () => {}
          });
        }
      },
      error: () => {
        this.isLoading = false;
        this.errorMessage = 'Failed to load communities.';
      }
    });
  }

  isJoined(communityId: number): boolean {
    return this.joinedCommunityIds.has(communityId);
  }

  isPending(communityId: number): boolean {
    return this.pendingCommunityIds.has(communityId);
  }

  toggleJoin(community: Community): void {
    if (!this.authService.currentUserValue) {
      return;
    }

    if (this.isJoined(community.id)) {
      this.communityService.leaveCommunity(community.id).subscribe({
        next: () => {
          this.joinedCommunityIds.delete(community.id);
          community.memberCount = Math.max(0, community.memberCount - 1);
        },
        error: (err) => {
          if (err.status === 400 || err.status === 404) {
            this.joinedCommunityIds.delete(community.id);
          }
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
        error: (err) => {
          if (err.status === 400 && err.error?.message?.includes('already a member')) {
            this.joinedCommunityIds.add(community.id);
          }
        }
      });
    }
  }
}
