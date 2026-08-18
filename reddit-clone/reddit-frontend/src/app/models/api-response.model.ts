/**
 * Generic API Response Envelope
 */
export interface ApiResponse<T> {
  success: boolean;
  statusCode: number;
  status: string;
  code: string;
  message: string;
  data: T;
  timestamp: string;
}

/**
 * Standard Paginated Response Model
 */
export interface PagedResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  isFirst: boolean;
  isLast: boolean;
  hasNext: boolean;
  hasPrevious: boolean;
}
