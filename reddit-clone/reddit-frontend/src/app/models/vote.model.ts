/**
 * Vote Models
 */

export type TargetType = 'POST' | 'COMMENT';

export interface CastVoteRequest {
  targetType: TargetType;
  targetId: string;
  direction: number; // +1, -1, 0
}

export interface VoteResponse {
  targetType: TargetType;
  targetId: string;
  userVote: number;
  currentScore: number;
}

export interface VoteStatusDto {
  targetType: TargetType;
  targetId: string;
  userVote: number;
  score: number;
}
