import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import {
  Comment,
  CommentDetailResponse,
  CommentPageResponse,
  CreateCommentRequest,
  UpdateCommentRequest
} from '../models/comment.model';
import { ApiResponse } from '../models/api-response.model';

/**
 * Service for REST Interactions with Comments
 */
@Injectable({
  providedIn: 'root'
})
export class CommentService {
  private readonly baseUrl = '/api/v1';

  constructor(private http: HttpClient) {}

  /**
   * Fetch paginated top-level comments for a post
   */
  getTopLevelComments(
    postId: number,
    sort: 'new' | 'top' = 'new',
    cursor?: string | null,
    limit: number = 20
  ): Observable<CommentPageResponse> {
    let params = new HttpParams()
      .set('sort', sort)
      .set('limit', limit.toString());
    if (cursor) {
      params = params.set('cursor', cursor);
    }
    return this.http.get<ApiResponse<CommentPageResponse> | CommentPageResponse>(`${this.baseUrl}/posts/${postId}/comments`, { params }).pipe(
      map((res: any) => res?.data || res)
    );
  }

  /**
   * Fetch direct replies under a parent comment (branch loading)
   */
  getReplies(
    commentId: string,
    sort: 'new' | 'top' = 'new',
    cursor?: string | null,
    limit: number = 20
  ): Observable<CommentPageResponse> {
    let params = new HttpParams()
      .set('sort', sort)
      .set('limit', limit.toString());
    if (cursor) {
      params = params.set('cursor', cursor);
    }
    return this.http.get<ApiResponse<CommentPageResponse> | CommentPageResponse>(`${this.baseUrl}/comments/${commentId}/replies`, { params }).pipe(
      map((res: any) => res?.data || res)
    );
  }

  /**
   * Get single comment + ancestor path up to root (depth-capped)
   */
  getCommentWithAncestors(commentId: string): Observable<CommentDetailResponse> {
    return this.http.get<ApiResponse<CommentDetailResponse> | CommentDetailResponse>(`${this.baseUrl}/comments/${commentId}`).pipe(
      map((res: any) => res?.data || res)
    );
  }

  /**
   * Create a top-level comment on a post
   */
  createComment(postId: number, content: string): Observable<Comment> {
    const body: CreateCommentRequest = { content };
    return this.http.post<ApiResponse<Comment> | Comment>(`${this.baseUrl}/posts/${postId}/comments`, body).pipe(
      map((res: any) => res?.data || res)
    );
  }

  /**
   * Create a reply to an existing comment (arbitrary depth)
   */
  createReply(commentId: string, content: string): Observable<Comment> {
    const body: CreateCommentRequest = { content };
    return this.http.post<ApiResponse<Comment> | Comment>(`${this.baseUrl}/comments/${commentId}/replies`, body).pipe(
      map((res: any) => res?.data || res)
    );
  }

  /**
   * Edit comment content (author only)
   */
  editComment(commentId: string, content: string): Observable<Comment> {
    const body: UpdateCommentRequest = { content };
    return this.http.put<ApiResponse<Comment> | Comment>(`${this.baseUrl}/comments/${commentId}`, body).pipe(
      map((res: any) => res?.data || res)
    );
  }

  /**
   * Tombstone delete comment (author only)
   */
  deleteComment(commentId: string): Observable<void> {
    return this.http.delete<ApiResponse<void> | void>(`${this.baseUrl}/comments/${commentId}`).pipe(
      map(() => void 0)
    );
  }

  /**
   * Vote on comment
   */
  voteComment(commentId: string, direction: number): Observable<Comment> {
    return this.http.post<ApiResponse<Comment> | Comment>(`${this.baseUrl}/comments/${commentId}/vote`, { direction }).pipe(
      map((res: any) => res?.data || res)
    );
  }
}
