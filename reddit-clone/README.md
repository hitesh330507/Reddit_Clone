# 🔴 Reddit Clone — Full-Stack Distributed Microservices Platform

[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.1-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Java](https://img.shields.io/badge/Java-21%20%2F%2025-ED8B00?logo=openjdk&logoColor=white)](https://www.oracle.com/java/)
[![Angular](https://img.shields.io/badge/Angular-15%20(Standalone)-DD0031?logo=angular&logoColor=white)](https://angular.io/)
[![MariaDB](https://img.shields.io/badge/MariaDB-11.4-003545?logo=mariadb&logoColor=white)](https://mariadb.org/)
[![MongoDB](https://img.shields.io/badge/MongoDB-7.0-47A248?logo=mongodb&logoColor=white)](https://www.mongodb.com/)
[![Redis](https://img.shields.io/badge/Redis-7.2-DC382D?logo=redis&logoColor=white)](https://redis.io/)
[![Docker](https://img.shields.io/badge/Docker%20Compose-Ready-2496ED?logo=docker&logoColor=white)](https://www.docker.com/)

A production-grade, distributed full-stack social discussion platform modeled after Reddit. Built using a **polyglot persistence microservices architecture** with Spring Boot 3.4 on the backend and a modern **Angular 15 Single Page Application (Standalone Components)** on the frontend.

---

## 📑 Table of Contents

- [System Architecture](#-system-architecture)
- [Technology Stack](#-technology-stack)
- [Microservices Deep Dive](#-microservices-deep-dive)
  - [1. API Gateway (`gateway`)](#1-api-gateway-gateway--port-8080)
  - [2. Auth Service (`auth-service`)](#2-auth-service-auth-service--port-8081)
  - [3. Community Service (`community-service`)](#3-community-service-community-service--port-8082)
  - [4. Post Service (`post-service`)](#4-post-service-post-service--port-8083)
  - [5. Comment Service (`comment-service`)](#5-comment-service-comment-service--port-8084)
  - [6. Vote Service (`vote-service`)](#6-vote-service-vote-service--port-8085)
  - [7. Frontend Application (`reddit-frontend`)](#7-frontend-application-reddit-frontend--port-4200)
- [Database Schemas & Data Models](#-database-schemas--data-models)
- [REST API Specification](#-rest-api-specification)
- [Key Features & User Workflows](#-key-features--user-workflows)
- [Getting Started & Local Setup](#-getting-started--local-setup)
- [Environment Configuration](#-environment-configuration)
- [Testing & Quality Assurance](#-testing--quality-assurance)

---

## 🏗️ System Architecture

```
                                      +------------------------------------+
                                      |     Angular 15 Single Page App     |
                                      |  (Standalone Components, Port 4200)|
                                      +-----------------+------------------+
                                                        |
                                                        |  HTTP / REST (JWT Bearer)
                                                        v
                                      +------------------------------------+
                                      |       Spring Cloud Gateway         |
                                      |  (Port 8080, Netty, Non-Blocking)  |
                                      +-----------------+------------------+
                                                        |
         +--------------------+-------------------------+-------------------------+--------------------+
         |                    |                         |                         |                    |
         v                    v                         v                         v                    v
+-----------------+  +-----------------+       +-----------------+       +-----------------+  +-----------------+
|  Auth Service   |  | Community Svc   |       |  Post Service   |       |  Comment Svc    |  |  Vote Service   |
|   (Port 8081)   |  |   (Port 8082)   |       |   (Port 8083)   |       |   (Port 8084)   |  |   (Port 8085)   |
+--------+--------+  +--------+--------+       +--------+--------+       +--------+--------+  +--------+--------+
         |                    |                         |                         |                    |
         | Flyway / JPA       | Flyway / JPA            | Flyway / JPA            | Spring Data Mongo  | Flyway / JPA
         v                    v                         v                         v                    v
+-----------------+  +-----------------+       +-----------------+       +-----------------+  +-----------------+
|  MariaDB 11.4   |  |  MariaDB 11.4   |       |  MariaDB 11.4   |       |   MongoDB 7.0   |  |  MariaDB 11.4   |
| (users, tokens) |  | (communities,   |       | (posts table)   |       | (comments doc)  |  | (votes audit)   |
+-----------------+  |  members, join) |       +--------+--------+       +--------+--------+  +--------+--------+
                     +-----------------+                |                         |                    |
                                                        | Redis Cache-Aside       | Redis Branch Cache | Redis INCRBY
                                                        v                         v                    v
                                               +----------------------------------------------------------------+
                                               |                   Redis 7.2 In-Memory Store                    |
                                               | (post:{id}, comments:children:{id}, score:{targetType}:{id})   |
                                               +----------------------------------------------------------------+
```

### Network & Security Boundary
- **Unified Public Ingress**: The Angular frontend interacts solely with the **API Gateway** on port `8080`.
- **Stateless Downstream Forwarding**: Gateway verifies JWT signatures, extracts user claims, and injects trusted identity headers (`X-User-Id`, `X-User-Name`) downstream.
- **Polyglot Persistence**: MariaDB handles relational ACID data (users, communities, posts, votes); MongoDB handles arbitrary-depth hierarchical comment documents; Redis provides microsecond caching and atomic score operations.

---

## 🛠️ Technology Stack

| Layer / Domain | Technologies & Libraries | Purpose |
|---|---|---|
| **Backend Framework** | Spring Boot `3.4.1`, Spring Cloud `2024.0.0` | Core microservice framework, auto-configuration, dependency injection |
| **Language & Runtime** | Java 21 / Java 25 (Temurin OpenJDK) | Modern Java with records, pattern matching, and virtual threads |
| **API Gateway** | Spring Cloud Gateway, Spring WebFlux, Project Reactor, Netty | Centralized non-blocking reverse proxy, route routing, header enrichment |
| **Relational Database** | MariaDB `11.4`, Spring Data JPA, Hibernate `6.6` | Persistent transactional storage for Auth, Communities, Posts, and Votes |
| **Document Database** | MongoDB `7.0`, Spring Data MongoDB | High-performance document storage with compound indexes for nested comments |
| **In-Memory Cache** | Redis `7.2-alpine`, Lettuce, `StringRedisTemplate` | Cache-aside for posts, thread branch caching, and atomic score counters |
| **Database Migrations**| Flyway `10.11.0` (Flyway MySQL) | Versioned, automated DDL migrations across all MariaDB microservices |
| **Security & Auth** | Spring Security, JJWT `0.12.6`, BCrypt (strength 12) | Stateless HMAC-SHA256 JWT tokens, salted password hashing |
| **Frontend Framework** | Angular `15.2.11` (Standalone Components Architecture) | Modern SPA UI with zero `NgModule` boilerplate |
| **State & Async** | RxJS `7.8.0` (`BehaviorSubject`, `Observable`, `debounceTime`) | Reactive cross-component state management and event streams |
| **Forms & Routing** | Angular Reactive Forms, Angular Router | Form validation, dynamic routing, route guards (`authGuard`) |
| **Web Server** | Nginx `1.27-alpine` | Containerized SPA delivery with client-side routing fallback |
| **API Docs & Monitoring**| SpringDoc OpenAPI `2.3.0` / `2.7.0` (Swagger UI), Spring Actuator | OpenAPI 3.0 interactive documentation and health monitoring |
| **Build & Tooling** | Gradle `8.x` / `9.x` (Kotlin DSL), npm, Docker & Docker Compose | Multi-module build system and container orchestration |

---

## 🔬 Microservices Deep Dive

### 1. API Gateway (`gateway` — Port 8080)
- **Role**: Single entry point for all frontend and external API traffic.
- **Key Capabilities**:
  - **Dynamic URL Rewriting**: Automatically strips `/api/v1` prefixes and forwards cleanly to downstream microservices.
  - **Centralized JWT Authentication Filter**: Intercepts `Authorization: Bearer <token>` headers, cryptographically validates signatures, and parses claims without touching any database.
  - **Identity Header Propagation**: Injects `X-User-Id` and `X-User-Name` HTTP headers into downstream requests, freeing individual microservices from JWT parsing boilerplate.
  - **Correlation ID Tracking**: Injects unique tracing identifiers into each request lifecycle.
  - **CORS Management**: Uniform cross-origin policy enforcement across all microservices.

```mermaid
sequenceDiagram
    autonumber
    actor Client as Frontend Client
    participant GW as API Gateway (Port 8080)
    participant Micro as Downstream Service (e.g. Post Service)

    Client->>GW: POST /api/v1/posts [Header: Authorization: Bearer <JWT>]
    GW->>GW: JwtAuthenticationGatewayFilter verifies HMAC-SHA256 signature & expiry
    GW->>GW: Extract claims (userId=42, username="alice")
    GW->>Micro: POST /posts [Enriched Headers: X-User-Id: 42, X-User-Name: "alice"]
    Micro->>Micro: Trust X-User-Id header directly without re-authenticating
    Micro-->>GW: 201 Created
    GW-->>Client: 201 Created
```

---

### 2. Auth Service (`auth-service` — Port 8081)
- **Role**: Identity authority, user registration, credential verification, and token issuance.
- **Key Capabilities**:
  - **Stateless Tokens**: Signs HMAC-SHA256 JWT tokens containing `userId`, `username`, and `email` claims with a 24-hour expiration TTL.
  - **Password Security**: Uses salted `BCryptPasswordEncoder` with strength 12 to prevent rainbow table attacks.
  - **Token Validation Endpoint**: `/api/v1/auth/validate` provides programmatic verification of token integrity and claims.

```mermaid
sequenceDiagram
    autonumber
    actor User as User / Frontend
    participant Gateway as API Gateway
    participant Auth as Auth Service
    participant DB as MariaDB (users)

    User->>Gateway: POST /api/v1/auth/login {username, password}
    Gateway->>Auth: Forward request
    Auth->>DB: findByUsername(username)
    alt Invalid Credentials
        Auth-->>User: 401 Unauthorized ("Invalid credentials")
    else Valid Credentials
        Auth->>Auth: Generate signed JWT (24h TTL)
        Auth-->>User: 200 OK {accessToken, tokenType: "Bearer", userId, username, email}
    end
```

---

### 3. Community Service (`community-service` — Port 8082)
- **Role**: Subreddit lifecycle, privacy gating (`PUBLIC` vs `PRIVATE`), role-based memberships (`MEMBER`, `MODERATOR`), and join request moderation.
- **Key Capabilities**:
  - **Privacy Access Gating**:
    - `PUBLIC`: Open discovery, reading, and direct joining for all users.
    - `PRIVATE`: Fully locked for non-members; posts, comments, and interactions are blocked until an approved join request is granted by a moderator.
  - **Join Request State Machine**:
    ```
    [User Submits Join Request] ---> (PENDING)
                                       |
               +-----------------------+-----------------------+
               |                                               |
        [Moderator Approves]                            [Moderator Rejects]
               |                                               |
               v                                               v
           (APPROVED)                                      (REJECTED)
               |
        [Added to `community_members`]
    ```
  - **Moderator Dashboard Tools**: Subreddit creators automatically receive `MODERATOR` permissions, allowing them to inspect pending requests, view applicant details, and approve/reject with a single click.
  - **Inter-Service Access Gating**: Provides `/api/v1/communities/{id}/can-access` for `post-service` to enforce privacy rules before serving content.

---

### 4. Post Service (`post-service` — Port 8083)
- **Role**: Post publishing, full text & keyword search, community post feeds, and personalized home feed aggregation.
- **Key Capabilities**:
  - **Redis Cache-Aside Pattern (Lazy Loading)**:
    - `GET /posts/{id}` checks Redis cache key `post:{id}` first.
    - **Cache Hit**: Serves pre-serialized JSON instantly (< 5ms response time).
    - **Cache Miss**: Reads MariaDB, populates Redis cache with a 10-minute TTL, and returns the response.
    - **Atomic Invalidation**: On post updates (`PUT`) or soft deletions (`DELETE`), the Redis key is evicted immediately to eliminate stale reads.
  - **Access Gate Verification**: Before returning posts from private communities, `post-service` verifies member permissions against `community-service`.
  - **Personalized Feed Generation**: Queries `community-service` for all community IDs joined by the user and executes an indexed `IN (:communityIds)` query ordered by `created_at DESC` or `score DESC`.

```mermaid
sequenceDiagram
    autonumber
    actor Client as User / Frontend
    participant Gateway as API Gateway
    participant PostSvc as Post Service
    participant Redis as Redis Cache
    participant CommSvc as Community Service
    participant DB as MariaDB

    Client->>Gateway: GET /api/v1/posts/{postId} (X-User-Id: 100)
    Gateway->>PostSvc: Forward request
    PostSvc->>Redis: GET post:{postId}
    alt Cache Hit
        Redis-->>PostSvc: Return cached Post JSON
    else Cache Miss
        PostSvc->>DB: SELECT * FROM posts WHERE id = postId
        PostSvc->>Redis: SET post:{postId} (TTL = 10m)
    end
    PostSvc->>CommSvc: GET /communities/{commId}/can-access?userId=100
    alt Access Granted
        PostSvc-->>Client: 200 OK (PostResponse)
    else Access Denied (Private Community)
        PostSvc-->>Client: 403 Forbidden ("Private community access denied")
    end
```

---

### 5. Comment Service (`comment-service` — Port 8084)
- **Role**: Multi-level recursive discussion threads, cursor-based pagination, ancestor hierarchy traversal, and soft-delete preservation.
- **Key Capabilities**:
  - **MongoDB Polyglot Persistence**: Stores hierarchical comments in a flexible document schema with compound indexes (`{'postId': 1, 'parentId': 1, 'createdAt': -1}`) for fast nested branch queries.
  - **Cursor-Based Pagination**: Prevents pagination drift on high-frequency threads using base64-encoded cursors.
  - **Atomic Branch Counter**: Uses MongoDB `findAndModify` with `$inc: { replyCount: 1 }` to guarantee accurate reply counts under high concurrency.
  - **Redis Branch Caching**: Caches top-level comment replies (`comments:children:{parentId}:page1`) for instant thread expansion.
  - **Tombstone Semantics**: Deleting a parent comment with active children marks `deleted: true` and replaces the text with `"[deleted]"` while maintaining the recursive child hierarchy intact.
  - **Deep-Link Ancestor Walk**: Resolves any deep-linked comment (`/posts/:postId/comments/:commentId`) and reconstructs the ancestor trail up to 50 levels deep.

---

### 6. Vote Service (`vote-service` — Port 8085)
- **Role**: Upvoting, downvoting, vote toggling, durable audit persistence, and atomic score counters.
- **Key Capabilities**:
  - **Dual-Storage Architecture**:
    - **MariaDB (`votes` table)**: Persists individual user votes (`userId`, `targetType`, `targetId`, `direction`) with unique constraints (`uq_user_target`) for transactional auditability.
    - **Redis (`score:{targetType}:{targetId}`)**: In-memory atomic integer counters manipulated with `INCRBY` to handle high-frequency vote spikes without database write contention.
  - **Vote State Machine & Delta Math**:
    | Current State | User Action | Delta Applied | New State | Database Action | Redis Command |
    |---|---|---|---|---|---|
    | None (`0`) | Upvote (`+1`) | `+1` | `+1` | `INSERT (direction = 1)` | `INCRBY score:target 1` |
    | None (`0`) | Downvote (`-1`) | `-1` | `-1` | `INSERT (direction = -1)` | `INCRBY score:target -1` |
    | Upvoted (`+1`) | Upvote again (`+1`) | `-1` | `0` (Neutral) | `DELETE` | `INCRBY score:target -1` |
    | Upvoted (`+1`) | Downvote (`-1`) | `-2` | `-1` (Flipped) | `UPDATE (direction = -1)` | `INCRBY score:target -2` |
    | Downvoted (`-1`) | Upvote (`+1`) | `+2` | `+1` (Flipped) | `UPDATE (direction = 1)` | `INCRBY score:target 2` |
    | Downvoted (`-1`) | Downvote again (`-1`) | `+1` | `0` (Neutral) | `DELETE` | `INCRBY score:target 1` |
  - **Batch Status Lookup (`/votes/status`)**: Accepts up to 100 post/comment IDs in a single HTTP request to hydrate user vote states and scores across feed cards in a single round-trip.

---

### 7. Frontend Application (`reddit-frontend` — Port 4200)
- **Role**: High-performance Angular 15 Single Page Application featuring a dark Reddit design aesthetic.
- **Component Architecture**:
  - **Standalone Components**: Modular architecture without `NgModule` declarations.
  - **Recursive Tree Rendering**: `CommentNodeComponent` recursively invokes itself using `forwardRef(() => CommentNodeComponent)` to render nested replies with lazy expansion.
  - **Live Debounced Global Search**: Navbar input listens with `debounceTime(250ms)` and queries backend search endpoints to display instant autocomplete preview cards for matching communities and posts.
  - **Dedicated Search Page (`/search?q=...`)**: Full search results page with **All Results**, **Posts**, and **Communities** tabs.
  - **Private Community Lock Screen**: Non-members navigating to private subreddits see an intuitive lock screen with real-time join request status badges (`Request to Join`, `Request Pending`, `Cancel Request`).
  - **Moderator Dashboard**: Collapsible management panel displaying pending join requests with one-click **Approve** and **Reject** buttons.
  - **Optimistic Voting UI**: Immediate button color toggling and score updates with backend error recovery.

```mermaid
graph TD
    App["AppComponent (Router Outlet)"] --> Navbar["NavbarComponent (Global Search & Auth State)"]
    App --> MainView["Main View (Router Outlet)"]

    MainView --> Feed["FeedComponent (Home Feed & Sorting)"]
    MainView --> CommList["CommunityListComponent (Explore & Filter)"]
    MainView --> CommDetail["CommunityDetailComponent (Gated Feed & Mod Tools)"]
    MainView --> Search["SearchResultsComponent (Tabs & Result Cards)"]
    MainView --> PostDetail["PostDetailComponent (Content & Vote Widget)"]
    PostDetail --> CommentNode["CommentNodeComponent (Recursive Hierarchy)"]
    MainView --> CreateComm["CreateCommunityComponent (Public/Private Selector)"]
    MainView --> CreatePost["CreatePostComponent (Community Selector & Body)"]
```

---

## 🗄️ Database Schemas & Data Models

### MariaDB Relational Schemas

#### 1. `users` Table (`auth-service` / MariaDB `reddit_db`)
```sql
CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    email VARCHAR(100) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_username (username),
    INDEX idx_email (email)
);
```

#### 2. `communities` Table (`community-service` / MariaDB `reddit_db`)
```sql
CREATE TABLE communities (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(25) NOT NULL UNIQUE,
    description VARCHAR(500) NOT NULL,
    created_by BIGINT NOT NULL,
    visibility VARCHAR(10) NOT NULL DEFAULT 'PUBLIC', -- 'PUBLIC' or 'PRIVATE'
    member_count INT DEFAULT 1,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_name (name),
    INDEX idx_visibility (visibility)
);
```

#### 3. `community_members` Table (`community-service` / MariaDB `reddit_db`)
```sql
CREATE TABLE community_members (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    community_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    username VARCHAR(100),
    role VARCHAR(20) NOT NULL DEFAULT 'MEMBER', -- 'MEMBER' or 'MODERATOR'
    joined_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uq_community_user (community_id, user_id),
    FOREIGN KEY (community_id) REFERENCES communities(id) ON DELETE CASCADE
);
```

#### 4. `community_join_requests` Table (`community-service` / MariaDB `reddit_db`)
```sql
CREATE TABLE community_join_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    community_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    username VARCHAR(100),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING', -- 'PENDING', 'APPROVED', 'REJECTED'
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uq_join_req_community_user (community_id, user_id),
    INDEX idx_join_req_comm_status (community_id, status),
    FOREIGN KEY (community_id) REFERENCES communities(id) ON DELETE CASCADE
);
```

#### 5. `posts` Table (`post-service` / MariaDB `reddit_db`)
```sql
CREATE TABLE posts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    author_id BIGINT NOT NULL,
    author_username VARCHAR(100),
    community_id BIGINT NOT NULL,
    community_name VARCHAR(100),
    title VARCHAR(300) NOT NULL,
    body TEXT NOT NULL,
    post_type VARCHAR(20) NOT NULL DEFAULT 'TEXT', -- 'TEXT', 'LINK', 'IMAGE'
    score INT DEFAULT 0,
    comment_count INT DEFAULT 0,
    deleted BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_community_created (community_id, created_at),
    INDEX idx_community_score (community_id, score),
    INDEX idx_author (author_id)
);
```

#### 6. `votes` Table (`vote-service` / MariaDB `reddit_db`)
```sql
CREATE TABLE votes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    target_type VARCHAR(20) NOT NULL, -- 'POST' or 'COMMENT'
    target_id VARCHAR(50) NOT NULL,
    direction SMALLINT NOT NULL,      -- +1 (Upvote) or -1 (Downvote)
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uq_user_target (user_id, target_type, target_id),
    INDEX idx_target (target_type, target_id)
);
```

---

### MongoDB Document Schema (`comment-service` / MongoDB `reddit_comments`)

```json
{
  "_id": "66bc8d8a7e506101a129c8b4",
  "postId": 25,
  "parentId": "66bc8d557e506101a129c8b0",
  "authorId": 100,
  "content": "This is a nested reply in the thread.",
  "score": 42,
  "replyCount": 3,
  "deleted": false,
  "createdAt": "2026-08-17T05:00:15Z",
  "updatedAt": "2026-08-17T05:00:15Z"
}
```

**MongoDB Compound Indexes**:
- `{'postId': 1, 'parentId': 1, 'createdAt': -1}`: Fast sorting of top-level comments by time.
- `{'postId': 1, 'parentId': 1, 'score': -1}`: Fast sorting of top-level comments by score.
- `{'parentId': 1, 'createdAt': -1}`: Immediate lookup for child replies under a parent comment.

---

### Redis Key Patterns & Data Structures

| Key Pattern | Data Structure | TTL | Purpose |
|---|---|---|---|
| `post:{postId}` | String (JSON Serialized) | 10 min | Cache-aside for individual post details |
| `comments:children:{parentId}:page1` | String (JSON Array) | 5 min | Cached first page of replies under a comment branch |
| `score:{targetType}:{targetId}` | String (Atomic Integer) | None | Real-time score counter for posts & comments (`INCRBY`) |

---

## 📡 REST API Specification

All external requests route through the **API Gateway** at `http://localhost:8080/api/v1/...`.

### 🔐 Authentication (`/api/v1/auth`)
| Method | Endpoint | Headers / Body | Description |
|---|---|---|---|
| `POST` | `/auth/register` | Body: `{username, email, password}` | Register a new user and receive JWT token |
| `POST` | `/auth/login` | Body: `{username, password}` | Authenticate credentials and receive JWT token |
| `GET` | `/auth/me` | `Authorization: Bearer <token>` | Fetch profile of the authenticated user |
| `POST` | `/auth/validate` | Body: `{token}` | Verify token signature and claims |

### 🌐 Communities (`/api/v1/communities`)
| Method | Endpoint | Headers / Params | Description |
|---|---|---|---|
| `POST` | `/communities` | `Bearer <token>`, Body: `{name, description, visibility}` | Create a subreddit (`PUBLIC` or `PRIVATE`). Creator becomes `MODERATOR` |
| `GET` | `/communities` | `?page=0&size=50&visibility=ALL|PUBLIC|PRIVATE` | List paginated communities (newest first) |
| `GET` | `/communities/{id}` | `Bearer <token>` (optional) | Get community details, user role & pending join status |
| `GET` | `/communities/search` | `?q=tech&page=0&size=20` | Search communities by name/description |
| `POST` | `/communities/{id}/join` | `Bearer <token>` | Direct join (Public) or submit join request (Private) |
| `POST` | `/communities/{id}/leave` | `Bearer <token>` | Leave a community |
| `DELETE` | `/communities/{id}/join-requests` | `Bearer <token>` | Cancel pending join request |
| `GET` | `/communities/{id}/can-access` | `?userId=123` | Inter-service content access verification |
| `GET` | `/communities/{id}/join-requests` | `Bearer <token>` (Moderator only) | List pending join requests |
| `POST` | `/communities/{id}/join-requests/{reqId}/approve` | `Bearer <token>` (Moderator only) | Approve join request & enroll member |
| `POST` | `/communities/{id}/join-requests/{reqId}/reject` | `Bearer <token>` (Moderator only) | Reject join request |
| `GET` | `/communities/user/{userId}/communities` | *None* | List IDs of all communities joined by user |

### 📝 Posts (`/api/v1/posts`)
| Method | Endpoint | Headers / Params | Description |
|---|---|---|---|
| `POST` | `/posts` | `Bearer <token>`, Body: `{communityId, title, body, postType}` | Publish post (verifies community membership) |
| `GET` | `/posts/{id}` | `Bearer <token>` (optional) | Fetch post (Redis Cache-Aside + Access Gate) |
| `PUT` | `/posts/{id}` | `Bearer <token>`, Body: `{title, body}` | Update post content & invalidate Redis cache |
| `DELETE` | `/posts/{id}` | `Bearer <token>` | Soft-delete post (Author or Moderator) |
| `GET` | `/communities/{id}/posts` | `?sort=new|top&page=0&size=20` | Get posts for community (Gated for private) |
| `GET` | `/users/{userId}/feed` | `?sort=new|top&page=0&size=20` | Get personalized home feed from joined communities |
| `GET` | `/posts/search` | `?q=keyword&page=0&size=20` | Search posts by keyword across accessible communities |

### 💬 Comments (`/api/v1/comments`)
| Method | Endpoint | Headers / Params | Description |
|---|---|---|---|
| `POST` | `/posts/{postId}/comments` | `Bearer <token>`, Body: `{content, parentId?}` | Create top-level comment or nested reply |
| `GET` | `/posts/{postId}/comments` | `?sort=new|top&cursor=...&limit=20` | Get cursor-paginated top-level comments |
| `GET` | `/comments/{id}/replies` | `?sort=new|top&cursor=...&limit=20` | Get child replies under a comment branch |
| `GET` | `/comments/{id}/ancestors` | *None* | Deep-link ancestor chain walk up to 50 levels |
| `PUT` | `/comments/{id}` | `Bearer <token>`, Body: `{content}` | Edit comment (Author only) |
| `DELETE` | `/comments/{id}` | `Bearer <token>` | Soft-delete comment content (preserves child tree) |

### 🗳️ Votes (`/api/v1/votes`)
| Method | Endpoint | Headers / Params | Description |
|---|---|---|---|
| `POST` | `/votes` | `Bearer <token>`, Body: `{targetType, targetId, direction}` | Cast vote (`+1` / `-1`) or toggle off |
| `GET` | `/votes/status` | `Bearer <token>`, `?targetType=POST&targetIds=1,2,3` | Batch lookup of user vote states and total scores |
| `GET` | `/votes/score` | `?targetType=POST&targetId=25` | Get total score counter for single target |

---

## ✨ Key Features & User Workflows

### 1. Recursive Standalone Comment Tree
- **Self-Referencing Component**: `CommentNodeComponent` renders arbitrarily deep reply hierarchies via Angular Standalone imports.
- **Lazy Branch Loading**: Child replies load on demand when clicking `Replies (X)`, caching the branch in Redis.
- **Tombstone Preservation**: Deleting a parent comment flags `deleted: true`, displaying `[deleted]` in italics while keeping all replies interactive.
- **Deep-Link Breadcrumb Navigation**: Accessing `/posts/:postId/comments/:commentId` performs an ancestor walk, displaying the hierarchy trail (`Level 0 > Level 1 > ... > Target`) and opening direct replies.

### 2. Private Subreddits & Mod Approval Dashboard
- **Access Gating**: Non-members attempting to view private communities are stopped by a friendly lock screen.
- **Moderator Dashboard**: Subreddit creators gain access to a dedicated **Mod Tools** interface to inspect pending requests, view usernames, and approve/reject applicants with real-time count badges.

### 3. Live Debounced Search & Autocomplete
- **Instant Search Dropdown**: Typing into the global search bar debounces keystrokes (250ms) and provides a dropdown preview showing matching communities (with `🔒 Private` / `🌐 Public` badges) and matching posts.
- **Dedicated Results View (`/search?q=...`)**: Full search results page with tabbed filters for **All Results**, **Posts**, and **Communities**.

### 4. High-Concurrency Voting with Redis
- **Atomic Operations**: Redis `INCRBY` operations prevent score race conditions during viral traffic spikes.
- **Batch Resolution**: Angular Feed and Post Detail components resolve scores and active button states (`upvoted`, `downvoted`, `neutral`) in a single batch query.

---

## 🚀 Getting Started & Local Setup

### Prerequisites
- **Docker & Docker Compose** (Docker Desktop or Colima)
- **Java 21 or Java 25** (Temurin OpenJDK recommended)
- **Node.js 18+ & npm 9+**
- **Gradle 8+** (or use the included `./gradlew` wrapper)

---

### Option A: Complete Docker Compose Deployment (Recommended)

Run the entire platform — all databases, microservices, gateway, and frontend — with a single command:

```bash
# Navigate to the project root
cd reddit-clone

# Start all infrastructure, backend services, and frontend
docker compose up -d --build
```

#### Service URLs
| Service | URL |
|---|---|
| **Frontend Application** | [http://localhost:4200](http://localhost:4200) |
| **API Gateway** | [http://localhost:8080](http://localhost:8080) |
| **Auth Service Swagger** | [http://localhost:8081/swagger-ui.html](http://localhost:8081/swagger-ui.html) |
| **Community Service Swagger** | [http://localhost:8082/swagger-ui.html](http://localhost:8082/swagger-ui.html) |
| **Post Service Swagger** | [http://localhost:8083/swagger-ui.html](http://localhost:8083/swagger-ui.html) |
| **Comment Service Swagger** | [http://localhost:8084/swagger-ui.html](http://localhost:8084/swagger-ui.html) |
| **Vote Service Swagger** | [http://localhost:8085/swagger-ui.html](http://localhost:8085/swagger-ui.html) |

To view logs or stop the environment:
```bash
# Stream logs
docker compose logs -f

# Stop all containers
docker compose down
```

---

### Option B: Local Development Mode (Hybrid Setup)

Start data stores via Docker, then run microservices and the frontend locally for rapid live-reload development:

#### 1. Start Infrastructure Containers Only
```bash
cd reddit-clone
docker compose up -d mariadb mongodb redis
```

#### 2. Start Backend Microservices
Open separate terminal windows for each service:

```bash
# Terminal 1: Auth Service (Port 8081)
./gradlew :auth-service:bootRun

# Terminal 2: Community Service (Port 8082)
./gradlew :community-service:bootRun

# Terminal 3: Post Service (Port 8083)
./gradlew :post-service:bootRun

# Terminal 4: Comment Service (Port 8084)
./gradlew :comment-service:bootRun

# Terminal 5: Vote Service (Port 8085)
./gradlew :vote-service:bootRun

# Terminal 6: API Gateway (Port 8080)
./gradlew :gateway:bootRun
```

#### 3. Start Angular Frontend
```bash
# Terminal 7: Angular Frontend (Port 4200)
cd reddit-frontend
npm install
npm start
```
Navigate to [http://localhost:4200](http://localhost:4200) in your browser.

---

## ⚙️ Environment Configuration

The root `.env` file configures all shared secrets and service endpoints:

```properties
# ---------------------------------------------------------
# Database Configurations
# ---------------------------------------------------------
MARIADB_HOST=localhost
MARIADB_PORT=3306
MARIADB_DATABASE=reddit_db
MARIADB_USER=reddit_user
MARIADB_PASSWORD=reddit_password_123
MARIADB_ROOT_PASSWORD=root_password_123

MONGODB_HOST=localhost
MONGODB_PORT=27017
MONGODB_DATABASE=reddit_comments
MONGODB_USER=mongodb_user
MONGODB_PASSWORD=mongodb_password_123

REDIS_HOST=localhost
REDIS_PORT=6379
REDIS_PASSWORD=redis_password_123

# ---------------------------------------------------------
# Microservice Ports
# ---------------------------------------------------------
GATEWAY_PORT=8080
AUTH_SERVICE_PORT=8081
COMMUNITY_SERVICE_PORT=8082
POST_SERVICE_PORT=8083
COMMENT_SERVICE_PORT=8084
VOTE_SERVICE_PORT=8085

# ---------------------------------------------------------
# Security & JWT Secrets
# ---------------------------------------------------------
JWT_SECRET=reddit_clone_jwt_secret_key_very_long_string_at_least_256_bits_for_HS256_algorithm_minimum_requirement
```

---

## 🧪 Testing & Quality Assurance

### 1. Run All Backend Unit Tests
Execute the complete JUnit 5 test suite across all 6 Gradle submodules:
```bash
cd reddit-clone
./gradlew test
```

### 2. Run Specific Submodule Tests
```bash
# Test Auth Service
./gradlew :auth-service:test

# Test Community Service
./gradlew :community-service:test

# Test Post Service
./gradlew :post-service:test

# Test Comment Service
./gradlew :comment-service:test

# Test Vote Service
./gradlew :vote-service:test

# Test API Gateway
./gradlew :gateway:test
```

### 3. Run Frontend Unit Tests
Execute Karma / Jasmine tests for the Angular frontend:
```bash
cd reddit-clone/reddit-frontend
npm test -- --watch=false --browsers=ChromeHeadless
```

### 4. Service Health Checks
Verify microservice health status via Spring Boot Actuator:
```bash
curl http://localhost:8080/actuator/health
curl http://localhost:8081/actuator/health
curl http://localhost:8082/actuator/health
curl http://localhost:8083/actuator/health
curl http://localhost:8084/actuator/health
curl http://localhost:8085/actuator/health
```

---

## 📄 License

This project is licensed under the [MIT License](LICENSE).
