import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { PostService } from '../../services/post.service';
import { CommunityService } from '../../services/community.service';
import { CommentService } from '../../services/comment.service';
import { AuthService } from '../../services/auth.service';
import { VoteService } from '../../services/vote.service';
import { Post } from '../../models/post.model';
import { Community } from '../../models/community.model';
import { AncestorDto, Comment, CommentDetailResponse } from '../../models/comment.model';
import { CommentNodeComponent } from '../comment-node/comment-node.component';

@Component({
  selector: 'app-post-detail',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    RouterModule,
    CommentNodeComponent
  ],
  templateUrl: './post-detail.component.html',
  styleUrls: ['./post-detail.component.css']
})
export class PostDetailComponent implements OnInit {
  postId!: number;
  post: Post | null = null;
  community: Community | null = null;
  userVote = 0;
  isDeletingPost = false;

  // Deep-link state
  targetCommentId: string | null = null;
  targetCommentDetail: CommentDetailResponse | null = null;
  ancestors: AncestorDto[] = [];

  // Top-level comments state
  topLevelComments: Comment[] = [];
  sort: 'new' | 'top' = 'new';
  cursor: string | null = null;
  hasMoreComments = false;
  isLoadingComments = false;

  // Top-level comment creation form
  commentForm: FormGroup;
  isSubmittingComment = false;
  commentError: string | null = null;

  isLoading = true;
  errorMessage: string | null = null;

  constructor(
    private fb: FormBuilder,
    private route: ActivatedRoute,
    private router: Router,
    private postService: PostService,
    private communityService: CommunityService,
    private commentService: CommentService,
    private voteService: VoteService,
    public authService: AuthService
  ) {
    this.commentForm = this.fb.group({
      content: ['', [Validators.required, Validators.maxLength(5000)]]
    });
  }

  ngOnInit(): void {
    this.route.params.subscribe((params) => {
      this.postId = Number(params['postId'] || params['id']);
      this.targetCommentId = params['commentId'] || null;

      this.loadPost();

      if (this.targetCommentId) {
        // Deep-link route: /posts/:postId/comments/:commentId
        this.loadDeepLinkComment(this.targetCommentId);
      } else {
        // Standard post view: load top-level comments
        this.loadTopLevelComments();
      }
    });
  }

  loadPost(): void {
    this.isLoading = true;
    this.postService.getPost(this.postId).subscribe({
      next: (post) => {
        this.post = post;
        this.isLoading = false;
        this.loadCommunity(post.communityId);
        this.fetchPostVoteStatus();
      },
      error: (err) => {
        this.isLoading = false;
        if (err.status === 403) {
          this.errorMessage = '🔒 This post is in a private community. You must be an approved member to view it.';
        } else {
          this.errorMessage = 'Post not found.';
        }
      }
    });
  }

  private fetchPostVoteStatus(): void {
    if (!this.postId) return;
    this.voteService.getVoteStatus('POST', [this.postId.toString()]).subscribe({
      next: (statuses) => {
        if (statuses && statuses.length > 0 && this.post) {
          this.post.score = Number(statuses[0].score);
          this.userVote = statuses[0].userVote;
        }
      },
      error: () => {}
    });
  }

  private fetchCommentVoteStatuses(comments: Comment[]): void {
    if (!comments || comments.length === 0) return;
    const commentIds = comments.map((c) => c.id);
    this.voteService.getVoteStatus('COMMENT', commentIds).subscribe({
      next: (statuses) => {
        const map = new Map<string, { score: number; userVote: number }>();
        statuses.forEach((s) => map.set(s.targetId, { score: Number(s.score), userVote: s.userVote }));
        comments.forEach((comment) => {
          const status = map.get(comment.id);
          if (status) {
            comment.score = status.score;
            comment.userVote = status.userVote;
          }
        });
      },
      error: () => {}
    });
  }

  loadCommunity(communityId: number): void {
    this.communityService.getCommunity(communityId).subscribe({
      next: (comm) => {
        this.community = comm;
      },
      error: () => {}
    });
  }

  setSort(sort: 'new' | 'top'): void {
    if (this.sort !== sort) {
      this.sort = sort;
      this.cursor = null;
      this.topLevelComments = [];
      this.loadTopLevelComments();
    }
  }

  loadTopLevelComments(): void {
    this.isLoadingComments = true;
    this.commentService.getTopLevelComments(this.postId, this.sort, null, 20).subscribe({
      next: (resp) => {
        this.topLevelComments = resp.items || [];
        this.cursor = resp.nextCursor;
        this.hasMoreComments = resp.hasMore;
        this.isLoadingComments = false;
        this.fetchCommentVoteStatuses(this.topLevelComments);
      },
      error: () => {
        this.isLoadingComments = false;
      }
    });
  }

  loadMoreTopLevelComments(): void {
    if (!this.cursor || this.isLoadingComments) return;

    this.isLoadingComments = true;
    this.commentService.getTopLevelComments(this.postId, this.sort, this.cursor, 20).subscribe({
      next: (resp) => {
        const newComments = resp.items || [];
        this.topLevelComments = [...this.topLevelComments, ...newComments];
        this.cursor = resp.nextCursor;
        this.hasMoreComments = resp.hasMore;
        this.isLoadingComments = false;
        this.fetchCommentVoteStatuses(newComments);
      },
      error: () => {
        this.isLoadingComments = false;
      }
    });
  }

  loadDeepLinkComment(commentId: string): void {
    this.isLoadingComments = true;
    this.commentService.getCommentWithAncestors(commentId).subscribe({
      next: (resp) => {
        this.targetCommentDetail = resp;
        this.ancestors = resp.ancestors || [];
        this.topLevelComments = [resp.comment];
        this.isLoadingComments = false;
        this.fetchCommentVoteStatuses(this.topLevelComments);
      },
      error: () => {
        this.isLoadingComments = false;
        this.commentError = 'Deep-linked comment not found.';
      }
    });
  }

  submitTopLevelComment(): void {
    if (this.commentForm.invalid || !this.authService.currentUserValue) return;

    this.isSubmittingComment = true;
    this.commentError = null;
    const content = this.commentForm.value.content;

    this.commentService.createComment(this.postId, content).subscribe({
      next: (created) => {
        this.isSubmittingComment = false;
        this.commentForm.reset();
        // Prepend to top-level comments list immediately without full page reload
        this.topLevelComments.unshift(created);
        if (this.post) {
          this.post.commentCount++;
        }
      },
      error: (err) => {
        this.isSubmittingComment = false;
        this.commentError = err.error?.message || 'Failed to publish comment.';
      }
    });
  }

  onVotePost(direction: number): void {
    if (!this.authService.currentUserValue || !this.post) return;

    this.voteService.castVote('POST', this.postId.toString(), direction).subscribe({
      next: (resp) => {
        if (this.post) {
          this.post.score = Number(resp.currentScore);
        }
        this.userVote = resp.userVote;
      },
      error: () => {}
    });
  }

  get isAuthor(): boolean {
    return !!(this.post && this.authService.currentUserValue?.id === this.post.authorId);
  }

  get isModerator(): boolean {
    return this.community?.userRole === 'MODERATOR';
  }

  get canDeletePost(): boolean {
    return this.isAuthor || this.isModerator;
  }

  deletePost(): void {
    if (!this.post || this.isDeletingPost) return;

    const isModAction = this.isModerator && !this.isAuthor;
    const confirmMsg = isModAction
      ? `🛡️ Moderator Action: Are you sure you want to take down "${this.post.title}"?`
      : `Are you sure you want to delete this post? This cannot be undone.`;

    if (!confirm(confirmMsg)) return;

    this.isDeletingPost = true;
    this.postService.deletePost(this.postId).subscribe({
      next: () => {
        this.isDeletingPost = false;
        if (this.post?.communityId) {
          this.router.navigate(['/communities', this.post.communityId]);
        } else {
          this.router.navigate(['/feed']);
        }
      },
      error: (err) => {
        this.isDeletingPost = false;
        alert(err.error?.message || 'Failed to delete post.');
      }
    });
  }

  formatCommunityName(name?: string, id?: number): string {
    if (name && name.trim().length > 0) {
      return name.startsWith('r/') ? name : `r/${name}`;
    }
    if (this.community && this.community.name) {
      return this.community.name.startsWith('r/') ? this.community.name : `r/${this.community.name}`;
    }
    return id ? `r/community_${id}` : 'r/community';
  }

  formatDate(dateStr: string): string {
    if (!dateStr) return '';
    try {
      return new Date(dateStr).toLocaleDateString(undefined, {
        month: 'short',
        day: 'numeric',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit'
      });
    } catch {
      return dateStr;
    }
  }
}
