/**
 * Comment Models & Interfaces
 * In Angular/TypeScript, these interfaces match the MongoDB Comment Service REST API contracts.
 */

export interface Comment {
  id: string;
  postId: number;
  parentId: string | null;
  authorId?: number;
  authorUsername?: string;
  content: string;
  score: number;
  replyCount: number;
  deleted: boolean;
  createdAt: string;
  updatedAt: string;
  userVote?: number; // 1 for upvote, -1 for downvote, 0 for none
}

export interface CommentPageResponse {
  items: Comment[];
  nextCursor: string | null;
  hasMore: boolean;
}

export interface AncestorDto {
  id: string;
  authorId?: number;
  authorUsername?: string;
  contentSnippet: string;
  depth: number;
}

export interface CommentDetailResponse {
  comment: Comment;
  ancestors: AncestorDto[];
  totalDepth: number;
  truncated: boolean;
}

export interface CreateCommentRequest {
  content: string;
}

export interface UpdateCommentRequest {
  content: string;
}
