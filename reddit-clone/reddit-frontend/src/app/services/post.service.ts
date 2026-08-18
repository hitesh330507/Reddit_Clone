import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import { CreatePostRequest, FeedResponse, Post, UpdatePostRequest } from '../models/post.model';
import { ApiResponse, PagedResponse } from '../models/api-response.model';

/**
 * PostService
 * Handles post publishing, retrieving single posts, community post lists, and user feeds.
 */
@Injectable({
  providedIn: 'root'
})
export class PostService {
  private readonly baseUrl = '/api/v1';

  constructor(private http: HttpClient) {}

  /**
   * Create a post (User must be a member of the community)
   */
  createPost(request: CreatePostRequest): Observable<Post> {
    return this.http.post<ApiResponse<Post> | Post>(`${this.baseUrl}/posts`, request).pipe(
      map((res: any) => res?.data || res)
    );
  }

  /**
   * Get single post by ID (with Redis cache-aside on backend)
   */
  getPost(id: number): Observable<Post> {
    return this.http.get<ApiResponse<Post> | Post>(`${this.baseUrl}/posts/${id}`).pipe(
      map((res: any) => res?.data || res)
    );
  }

  /**
   * Get public discovery feed
   */
  getPublicFeed(
    sort: string = 'new',
    page: number = 0,
    size: number = 20
  ): Observable<FeedResponse> {
    const params = new HttpParams()
      .set('sort', sort)
      .set('page', page.toString())
      .set('size', size.toString());
    return this.http.get<ApiResponse<PagedResponse<Post>> | any>(`${this.baseUrl}/posts`, { params }).pipe(
      map((res) => this.mapToFeedResponse(res, page, size))
    );
  }

  /**
   * List posts in a specific community (sort: 'new' | 'top')
   */
  listCommunityPosts(
    communityId: number,
    sort: string = 'new',
    page: number = 0,
    size: number = 20
  ): Observable<FeedResponse> {
    const params = new HttpParams()
      .set('sort', sort)
      .set('page', page.toString())
      .set('size', size.toString());
    return this.http.get<ApiResponse<PagedResponse<Post>> | any>(`${this.baseUrl}/communities/${communityId}/posts`, { params }).pipe(
      map((res) => this.mapToFeedResponse(res, page, size))
    );
  }

  /**
   * Get personalized user feed from joined communities
   */
  getUserFeed(
    userId: number,
    sort: string = 'new',
    page: number = 0,
    size: number = 20
  ): Observable<FeedResponse> {
    const params = new HttpParams()
      .set('sort', sort)
      .set('page', page.toString())
      .set('size', size.toString());
    return this.http.get<ApiResponse<FeedResponse> | any>(`${this.baseUrl}/users/${userId}/feed`, { params }).pipe(
      map((res) => {
        const payload = res?.data || res;
        return {
          posts: payload?.posts || payload?.items || payload?.content || [],
          page: payload?.page !== undefined ? payload.page : payload?.number || page,
          size: payload?.size || size,
          totalElements: payload?.totalElements || 0,
          totalPages: payload?.totalPages || 0,
          isLastPage: payload?.isLastPage !== undefined ? payload.isLastPage : (payload?.isLast !== undefined ? payload.isLast : (payload?.last !== undefined ? payload.last : true))
        };
      })
    );
  }

  /**
   * Search posts across communities
   */
  searchPosts(query: string, page: number = 0, size: number = 20): Observable<FeedResponse> {
    const params = new HttpParams()
      .set('q', query)
      .set('page', page.toString())
      .set('size', size.toString());
    return this.http.get<ApiResponse<PagedResponse<Post>> | any>(`${this.baseUrl}/posts/search`, { params }).pipe(
      map((res) => this.mapToFeedResponse(res, page, size))
    );
  }

  /**
   * Update a post (Author only)
   */
  updatePost(id: number, request: UpdatePostRequest): Observable<Post> {
    return this.http.put<ApiResponse<Post> | Post>(`${this.baseUrl}/posts/${id}`, request).pipe(
      map((res: any) => res?.data || res)
    );
  }

  /**
   * Delete / Soft-delete a post (Author or Community Moderator)
   */
  deletePost(id: number): Observable<void> {
    return this.http.delete<ApiResponse<void> | void>(`${this.baseUrl}/posts/${id}`).pipe(
      map(() => void 0)
    );
  }

  private mapToFeedResponse(res: any, defaultPage: number, defaultSize: number): FeedResponse {
    const paged = res?.data || res;
    return {
      posts: paged?.items || paged?.content || paged?.posts || [],
      page: paged?.page !== undefined ? paged.page : paged?.number || defaultPage,
      size: paged?.size || defaultSize,
      totalElements: paged?.totalElements || 0,
      totalPages: paged?.totalPages || 0,
      isLastPage: paged?.isLast !== undefined ? paged.isLast : (paged?.isLastPage !== undefined ? paged.isLastPage : (paged?.last !== undefined ? paged.last : true))
    };
  }
}
