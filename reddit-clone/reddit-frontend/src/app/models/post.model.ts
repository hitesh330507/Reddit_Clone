/**
 * Post Models
 */

export interface Post {
  id: number;
  authorId?: number;
  authorUsername?: string;
  communityId: number;
  communityName?: string;
  title: string;
  body: string;
  postType: 'TEXT' | 'LINK' | 'MEDIA' | string;
  score: number;
  commentCount: number;
  deleted: boolean;
  createdAt: string;
  updatedAt: string;
  userVote?: number; // 1 for upvote, -1 for downvote, 0 for none
}

export interface CreatePostRequest {
  title: string;
  body: string;
  communityId: number;
  postType?: string;
}

export interface UpdatePostRequest {
  title: string;
  body: string;
}

export interface FeedResponse {
  posts: Post[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  isLastPage: boolean;
}
