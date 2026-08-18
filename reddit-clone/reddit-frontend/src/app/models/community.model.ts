/**
 * Community Models
 */

export interface CreateRuleRequest {
  title: string;
  description: string;
  orderIndex: number;
}

export interface CreateCommunityRequest {
  name: string;
  description: string;
  visibility?: 'PUBLIC' | 'PRIVATE';
  rules?: CreateRuleRequest[];
}

export interface Community {
  id: number;
  name: string;
  description: string;
  createdBy: number;
  visibility: 'PUBLIC' | 'PRIVATE' | string;
  memberCount: number;
  userRole?: string | null;
  hasPendingRequest?: boolean;
  pendingRequestCount?: number;
  createdAt: string;
}

export interface CommunityMember {
  id: number;
  userId: number;
  username?: string;
  role: 'MEMBER' | 'MODERATOR' | string;
  joinedAt?: string;
}

export interface CommunityRule {
  id: number;
  title: string;
  description: string;
  orderIndex: number;
}

export interface CommunityJoinRequest {
  id: number;
  communityId: number;
  userId: number;
  username?: string;
  status: 'PENDING' | 'APPROVED' | 'REJECTED' | string;
  createdAt: string;
}

export interface JoinCommunityResponse {
  status: string;
  message: string;
  joined: boolean;
  userRole?: string | null;
}

export interface CommunityAccessInfo {
  canAccess: boolean;
  isMember: boolean;
  isModerator: boolean;
  visibility: string;
}

export interface Page<T> {
  content: T[];
  items?: T[];
  totalPages: number;
  totalElements: number;
  size: number;
  number: number;
  page?: number;
  last: boolean;
  first: boolean;
  isLast?: boolean;
  isFirst?: boolean;
  empty: boolean;
}
