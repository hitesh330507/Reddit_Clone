/**
 * User & Authentication Models
 * Clean interfaces without exposed token strings (tokens are handled 100% via HttpOnly cookies).
 */

export interface User {
  id: number;
  username: string;
  email: string;
  roles: string[];
  createdAt?: string;
}

export interface UserResponse {
  id: number;
  username: string;
  email: string;
  roles: string[];
  createdAt?: string;
}

export interface LoginRequest {
  username: string;
  password: string;
}

export interface RegisterRequest {
  username: string;
  email: string;
  password: string;
}
