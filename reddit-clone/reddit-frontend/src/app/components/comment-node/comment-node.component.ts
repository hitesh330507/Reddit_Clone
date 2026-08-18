import { Component, Input, Output, EventEmitter, OnInit, forwardRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { CommentService } from '../../services/comment.service';
import { AuthService } from '../../services/auth.service';
import { VoteService } from '../../services/vote.service';
import { Comment } from '../../models/comment.model';

/**
 * Angular Concept: Recursive Standalone Component
 *
 * In modern Angular, a standalone component can render instances of itself recursively
 * simply by including `forwardRef(() => CommentNodeComponent)` in its `imports` array.
 *
 * Key Architecture Highlights:
 * 1. Lazy Loading: Child replies are NEVER fetched on initial render. They are only loaded
 *    branch-by-branch when the user clicks "View N replies".
 * 2. Arbitrary Depth: Children can have their own children indefinitely.
 * 3. Tombstone Preservation: When deleted, the node displays "[deleted]", but its child
 *    replies stay fully attached and interactive.
 */
@Component({
  selector: 'app-comment-node',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    RouterModule,
    forwardRef(() => CommentNodeComponent)
  ],
  templateUrl: './comment-node.component.html',
  styleUrls: ['./comment-node.component.css']
})
export class CommentNodeComponent implements OnInit {
  @Input() comment!: Comment;
  @Input() postId!: number;
  @Input() isHighlight = false;
  @Output() deleted = new EventEmitter<string>();

  // Lazy reply state
  isExpanded = false;
  replies: Comment[] = [];
  cursor: string | null = null;
  hasMoreReplies = false;
  isLoadingReplies = false;

  // Inline forms
  showReplyForm = false;
  replyForm: FormGroup;
  isSubmittingReply = false;

  isEditing = false;
  editForm: FormGroup;
  isSubmittingEdit = false;

  errorMessage: string | null = null;

  constructor(
    private fb: FormBuilder,
    private commentService: CommentService,
    private voteService: VoteService,
    public authService: AuthService
  ) {
    this.replyForm = this.fb.group({
      content: ['', [Validators.required, Validators.maxLength(5000)]]
    });

    this.editForm = this.fb.group({
      content: ['', [Validators.required, Validators.maxLength(5000)]]
    });
  }

  ngOnInit(): void {}

  /**
   * Check if logged-in user is the author of this comment
   */
  get isAuthor(): boolean {
    const user = this.authService.currentUserValue;
    if (!user) return false;
    if (this.comment.authorUsername && user.username === this.comment.authorUsername) {
      return true;
    }
    return !!this.comment.authorId && user.id === this.comment.authorId;
  }

  /**
   * Lazy load direct child replies
   */
  toggleReplies(): void {
    if (!this.isExpanded) {
      if (this.replies.length === 0 && this.comment.replyCount > 0) {
        this.loadReplies();
      }
      this.isExpanded = true;
    } else {
      this.isExpanded = false;
    }
  }

  loadReplies(): void {
    this.isLoadingReplies = true;
    this.errorMessage = null;

    this.commentService.getReplies(this.comment.id, 'new', null, 20).subscribe({
      next: (resp) => {
        this.replies = resp.items || [];
        this.cursor = resp.nextCursor;
        this.hasMoreReplies = resp.hasMore;
        this.isLoadingReplies = false;
        this.fetchRepliesVoteStatuses(this.replies);
      },
      error: () => {
        this.isLoadingReplies = false;
        this.errorMessage = 'Failed to load replies.';
      }
    });
  }

  loadMoreReplies(): void {
    if (!this.cursor || this.isLoadingReplies) return;

    this.isLoadingReplies = true;
    this.commentService.getReplies(this.comment.id, 'new', this.cursor, 20).subscribe({
      next: (resp) => {
        const newReplies = resp.items || [];
        this.replies = [...this.replies, ...newReplies];
        this.cursor = resp.nextCursor;
        this.hasMoreReplies = resp.hasMore;
        this.isLoadingReplies = false;
        this.fetchRepliesVoteStatuses(newReplies);
      },
      error: () => {
        this.isLoadingReplies = false;
      }
    });
  }

  private fetchRepliesVoteStatuses(replies: Comment[]): void {
    if (!replies || replies.length === 0) return;
    const replyIds = replies.map((r) => r.id);
    this.voteService.getVoteStatus('COMMENT', replyIds).subscribe({
      next: (statuses) => {
        const map = new Map<string, { score: number; userVote: number }>();
        statuses.forEach((s) => map.set(s.targetId, { score: Number(s.score), userVote: s.userVote }));
        replies.forEach((reply) => {
          const status = map.get(reply.id);
          if (status) {
            reply.score = status.score;
            reply.userVote = status.userVote;
          }
        });
      },
      error: () => {}
    });
  }

  toggleReplyForm(): void {
    if (!this.authService.currentUserValue) return;
    this.showReplyForm = !this.showReplyForm;
    if (this.showReplyForm) {
      this.replyForm.reset();
    }
  }

  submitReply(): void {
    if (this.replyForm.invalid) return;

    this.isSubmittingReply = true;
    const content = this.replyForm.value.content;

    this.commentService.createReply(this.comment.id, content).subscribe({
      next: (newReply) => {
        this.isSubmittingReply = false;
        this.showReplyForm = false;
        this.replyForm.reset();

        // Increment count and add to replies array
        this.comment.replyCount++;
        this.replies.unshift(newReply);
        this.isExpanded = true; // Ensure new reply is immediately visible
      },
      error: (err) => {
        this.isSubmittingReply = false;
        this.errorMessage = err.error?.message || 'Failed to post reply.';
      }
    });
  }

  startEdit(): void {
    if (!this.isAuthor || this.comment.deleted) return;
    this.editForm.patchValue({ content: this.comment.content });
    this.isEditing = true;
  }

  cancelEdit(): void {
    this.isEditing = false;
    this.editForm.reset();
  }

  submitEdit(): void {
    if (this.editForm.invalid) return;

    this.isSubmittingEdit = true;
    const newContent = this.editForm.value.content;

    this.commentService.editComment(this.comment.id, newContent).subscribe({
      next: (updated) => {
        this.isSubmittingEdit = false;
        this.comment.content = updated.content;
        this.comment.updatedAt = updated.updatedAt;
        this.isEditing = false;
      },
      error: (err) => {
        this.isSubmittingEdit = false;
        this.errorMessage = err.error?.message || 'Failed to update comment.';
      }
    });
  }

  onDelete(): void {
    if (!this.isAuthor || this.comment.deleted) return;
    if (!confirm('Are you sure you want to delete this comment?')) return;

    this.commentService.deleteComment(this.comment.id).subscribe({
      next: () => {
        // Tombstone update: retain parentId and children, mask content
        this.comment.deleted = true;
        this.comment.content = '[deleted]';
        this.deleted.emit(this.comment.id);
      },
      error: () => {
        this.errorMessage = 'Failed to delete comment.';
      }
    });
  }

  onVote(direction: number): void {
    if (!this.authService.currentUserValue) return;

    this.voteService.castVote('COMMENT', this.comment.id, direction).subscribe({
      next: (resp) => {
        this.comment.score = resp.currentScore;
        this.comment.userVote = resp.userVote;
      },
      error: () => {}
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
