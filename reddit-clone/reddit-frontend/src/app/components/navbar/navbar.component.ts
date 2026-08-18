import { Component, OnInit, OnDestroy, ElementRef, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterModule } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { Observable, Subject, Subscription } from 'rxjs';
import { debounceTime, distinctUntilChanged } from 'rxjs/operators';
import { AuthService } from '../../services/auth.service';
import { CommunityService } from '../../services/community.service';
import { PostService } from '../../services/post.service';
import { User } from '../../models/user.model';
import { Community } from '../../models/community.model';
import { Post } from '../../models/post.model';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [CommonModule, RouterModule, FormsModule],
  templateUrl: './navbar.component.html',
  styleUrls: ['./navbar.component.css']
})
export class NavbarComponent implements OnInit, OnDestroy {
  currentUser$: Observable<User | null>;
  searchQuery = '';
  showDropdown = false;
  isLoadingSuggestions = false;

  suggestedCommunities: Community[] = [];
  suggestedPosts: Post[] = [];

  private searchSubject = new Subject<string>();
  private searchSubscription?: Subscription;

  constructor(
    public authService: AuthService,
    private communityService: CommunityService,
    private postService: PostService,
    private router: Router,
    private eRef: ElementRef
  ) {
    this.currentUser$ = this.authService.currentUser$;
  }

  ngOnInit(): void {
    this.searchSubscription = this.searchSubject
      .pipe(
        debounceTime(250),
        distinctUntilChanged()
      )
      .subscribe((query) => {
        this.fetchSuggestions(query);
      });
  }

  ngOnDestroy(): void {
    this.searchSubscription?.unsubscribe();
  }

  onSearchInput(): void {
    const q = this.searchQuery.trim();
    if (q.length > 0) {
      this.showDropdown = true;
      this.searchSubject.next(q);
    } else {
      this.showDropdown = false;
      this.suggestedCommunities = [];
      this.suggestedPosts = [];
    }
  }

  private fetchSuggestions(query: string): void {
    if (!query) return;
    this.isLoadingSuggestions = true;

    // Fetch communities
    this.communityService.searchCommunities(query, 0, 4).subscribe({
      next: (page) => {
        this.suggestedCommunities = page.content || [];
        this.isLoadingSuggestions = false;
      },
      error: () => {
        this.suggestedCommunities = [];
        this.isLoadingSuggestions = false;
      }
    });

    // Fetch posts
    this.postService.searchPosts(query, 0, 4).subscribe({
      next: (resp: any) => {
        this.suggestedPosts = resp.content || resp.posts || [];
      },
      error: () => {
        this.suggestedPosts = [];
      }
    });
  }

  onSearchSubmit(): void {
    const q = this.searchQuery.trim();
    if (q) {
      this.showDropdown = false;
      this.router.navigate(['/search'], { queryParams: { q: q } });
    }
  }

  selectCommunity(communityId: number): void {
    this.showDropdown = false;
    this.searchQuery = '';
    this.router.navigate(['/communities', communityId]);
  }

  selectPost(postId: number): void {
    this.showDropdown = false;
    this.searchQuery = '';
    this.router.navigate(['/posts', postId]);
  }

  clearSearch(): void {
    this.searchQuery = '';
    this.showDropdown = false;
    this.suggestedCommunities = [];
    this.suggestedPosts = [];
  }

  @HostListener('document:click', ['$event'])
  clickout(event: MouseEvent): void {
    if (!this.eRef.nativeElement.contains(event.target)) {
      this.showDropdown = false;
    }
  }

  formatCommunityName(name?: string, id?: number): string {
    if (name && name.trim().length > 0) {
      return name.startsWith('r/') ? name : `r/${name}`;
    }
    return id ? `r/community_${id}` : 'r/community';
  }

  onLogout(): void {
    this.authService.logout();
  }
}
