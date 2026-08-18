import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import { CastVoteRequest, TargetType, VoteResponse, VoteStatusDto } from '../models/vote.model';
import { ApiResponse } from '../models/api-response.model';

/**
 * VoteService
 * Connects to Vote Microservice (`/api/v1/votes`) for casting votes and retrieving scores.
 */
@Injectable({
  providedIn: 'root'
})
export class VoteService {
  private readonly baseUrl = '/api/v1/votes';

  constructor(private http: HttpClient) {}

  /**
   * Cast, switch, or toggle off a vote (+1, -1, 0) on a post or comment
   */
  castVote(targetType: TargetType, targetId: string, direction: number): Observable<VoteResponse> {
    const body: CastVoteRequest = {
      targetType,
      targetId,
      direction
    };
    return this.http.post<ApiResponse<VoteResponse> | VoteResponse>(this.baseUrl, body).pipe(
      map((res: any) => res?.data || res)
    );
  }

  /**
   * Retrieve active user votes and current scores for a list of targets
   */
  getVoteStatus(targetType: TargetType, targetIds: string[]): Observable<VoteStatusDto[]> {
    const params = new HttpParams()
      .set('targetType', targetType)
      .set('targetIds', targetIds.join(','));
    return this.http.get<ApiResponse<VoteStatusDto[]> | VoteStatusDto[]>(`${this.baseUrl}/status`, { params }).pipe(
      map((res: any) => res?.data || res || [])
    );
  }
}
