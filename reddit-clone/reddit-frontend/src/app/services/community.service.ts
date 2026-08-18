import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import {
  Community,
  CommunityMember,
  CommunityRule,
  CommunityJoinRequest,
  JoinCommunityResponse,
  CommunityAccessInfo,
  CreateCommunityRequest,
  Page
} from '../models/community.model';
import { ApiResponse, PagedResponse } from '../models/api-response.model';

/**
 * CommunityService
 * Handles community creation, discovery, joining/leaving, join requests, and rules.
 */
@Injectable({
  providedIn: 'root'
})
export class CommunityService {
  private readonly baseUrl = '/api/v1/communities';

  constructor(private http: HttpClient) {}

  /**
   * Create a new community (Creator automatically becomes MODERATOR)
   */
  createCommunity(request: CreateCommunityRequest): Observable<Community> {
    return this.http.post<ApiResponse<Community> | Community>(this.baseUrl, request).pipe(
      map((res: any) => res?.data || res)
    );
  }

  /**
   * Get single community details by ID
   */
  getCommunity(id: number): Observable<Community> {
    return this.http.get<ApiResponse<Community> | Community>(`${this.baseUrl}/${id}`).pipe(
      map((res: any) => res?.data || res)
    );
  }

  /**
   * List paginated communities (for discovery page)
   */
  listCommunities(page: number = 0, size: number = 20, visibility?: string): Observable<Page<Community>> {
    let params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());
    if (visibility && visibility !== 'ALL') {
      params = params.set('visibility', visibility);
    }
    return this.http.get<ApiResponse<PagedResponse<Community>> | any>(this.baseUrl, { params }).pipe(
      map((res) => this.mapToPage(res, page, size))
    );
  }

  /**
   * Search communities by keyword
   */
  searchCommunities(query: string, page: number = 0, size: number = 20): Observable<Page<Community>> {
    const params = new HttpParams()
      .set('q', query)
      .set('page', page.toString())
      .set('size', size.toString());
    return this.http.get<ApiResponse<PagedResponse<Community>> | any>(`${this.baseUrl}/search`, { params }).pipe(
      map((res) => this.mapToPage(res, page, size))
    );
  }

  /**
   * Join a community (direct join for PUBLIC, join request for PRIVATE)
   */
  joinCommunity(id: number): Observable<JoinCommunityResponse> {
    return this.http.post<ApiResponse<JoinCommunityResponse> | JoinCommunityResponse>(`${this.baseUrl}/${id}/join`, {}).pipe(
      map((res: any) => res?.data || res)
    );
  }

  /**
   * Cancel pending join request for a private community
   */
  cancelJoinRequest(id: number): Observable<void> {
    return this.http.delete<ApiResponse<void> | void>(`${this.baseUrl}/${id}/join-requests`).pipe(
      map(() => void 0)
    );
  }

  /**
   * Leave a community
   */
  leaveCommunity(id: number): Observable<void> {
    return this.http.post<ApiResponse<void> | void>(`${this.baseUrl}/${id}/leave`, {}).pipe(
      map(() => void 0)
    );
  }

  /**
   * Check if the current authenticated user is a member of the community
   */
  checkIsMember(id: number): Observable<boolean> {
    return this.http.get<ApiResponse<boolean> | boolean>(`${this.baseUrl}/${id}/is-member`).pipe(
      map((res: any) => res?.data !== undefined ? res.data : res)
    );
  }

  /**
   * Check if the current user can access the community content
   */
  canAccessCommunity(id: number): Observable<CommunityAccessInfo> {
    return this.http.get<ApiResponse<CommunityAccessInfo> | CommunityAccessInfo>(`${this.baseUrl}/${id}/can-access`).pipe(
      map((res: any) => res?.data || res)
    );
  }

  /**
   * List pending join requests for a community (Moderator only)
   */
  getJoinRequests(communityId: number, page: number = 0, size: number = 20): Observable<Page<CommunityJoinRequest>> {
    const params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());
    return this.http.get<ApiResponse<PagedResponse<CommunityJoinRequest>> | any>(`${this.baseUrl}/${communityId}/join-requests`, { params }).pipe(
      map((res) => this.mapToPage(res, page, size))
    );
  }

  /**
   * Approve a join request (Moderator only)
   */
  approveJoinRequest(communityId: number, requestId: number): Observable<void> {
    return this.http.post<ApiResponse<void> | void>(`${this.baseUrl}/${communityId}/join-requests/${requestId}/approve`, {}).pipe(
      map(() => void 0)
    );
  }

  /**
   * Reject a join request (Moderator only)
   */
  rejectJoinRequest(communityId: number, requestId: number): Observable<void> {
    return this.http.post<ApiResponse<void> | void>(`${this.baseUrl}/${communityId}/join-requests/${requestId}/reject`, {}).pipe(
      map(() => void 0)
    );
  }

  /**
   * Get rules defined for a community
   */
  getCommunityRules(id: number): Observable<CommunityRule[]> {
    return this.http.get<ApiResponse<CommunityRule[]> | CommunityRule[]>(`${this.baseUrl}/${id}/rules`).pipe(
      map((res: any) => res?.data || res)
    );
  }

  /**
   * Get communities joined by a specific user (returns list of community IDs)
   */
  getUserCommunities(userId: number): Observable<number[]> {
    return this.http.get<ApiResponse<number[]> | number[]>(`${this.baseUrl}/user/${userId}/communities`).pipe(
      map((res: any) => res?.data || res)
    );
  }

  /**
   * List members of a community
   */
  listMembers(communityId: number, page: number = 0, size: number = 50): Observable<Page<CommunityMember>> {
    const params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());
    return this.http.get<ApiResponse<PagedResponse<CommunityMember>> | any>(`${this.baseUrl}/${communityId}/members`, { params }).pipe(
      map((res) => this.mapToPage(res, page, size))
    );
  }

  /**
   * Promote a member to Moderator (Moderator only)
   */
  addModerator(communityId: number, userId: number): Observable<void> {
    return this.http.post<ApiResponse<void> | void>(`${this.baseUrl}/${communityId}/moderators`, { userId }).pipe(
      map(() => void 0)
    );
  }

  /**
   * Demote a Moderator back to regular Member (Moderator only)
   */
  removeModerator(communityId: number, userId: number): Observable<void> {
    return this.http.delete<ApiResponse<void> | void>(`${this.baseUrl}/${communityId}/moderators/${userId}`).pipe(
      map(() => void 0)
    );
  }

  /**
   * Kick / remove a member from community (Moderator only)
   */
  kickMember(communityId: number, userId: number): Observable<void> {
    return this.http.delete<ApiResponse<void> | void>(`${this.baseUrl}/${communityId}/members/${userId}`).pipe(
      map(() => void 0)
    );
  }

  private mapToPage<T>(res: any, defaultPage: number, defaultSize: number): Page<T> {
    const paged = res?.data || res;
    const content = paged?.items || paged?.content || [];
    return {
      content,
      page: paged?.page !== undefined ? paged.page : paged?.number || defaultPage,
      size: paged?.size || defaultSize,
      totalElements: paged?.totalElements || content.length,
      totalPages: paged?.totalPages || 1,
      isLast: paged?.isLast !== undefined ? paged.isLast : (paged?.last !== undefined ? paged.last : true),
      isFirst: paged?.isFirst !== undefined ? paged.isFirst : (paged?.first !== undefined ? paged.first : true),
      empty: content.length === 0,
      number: paged?.page !== undefined ? paged.page : paged?.number || defaultPage,
      last: paged?.isLast !== undefined ? paged.isLast : (paged?.last !== undefined ? paged.last : true),
      first: paged?.isFirst !== undefined ? paged.isFirst : (paged?.first !== undefined ? paged.first : true)
    };
  }
}
