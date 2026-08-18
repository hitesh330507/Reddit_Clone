package com.redditclone.gateway.filter;

import com.redditclone.gateway.util.JwtTokenProvider;
import com.redditclone.gateway.util.TokenEncryptionService;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

@Component
public class JwtAuthenticationGatewayFilter implements GlobalFilter, Ordered {
    public static final String ACCESS_TOKEN_COOKIE_NAME = "jwt_access_token";
    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider tokenProvider;
    private final TokenEncryptionService tokenEncryptionService;

    public JwtAuthenticationGatewayFilter(JwtTokenProvider tokenProvider, TokenEncryptionService tokenEncryptionService) {
        this.tokenProvider = tokenProvider;
        this.tokenEncryptionService = tokenEncryptionService;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        HttpMethod method = request.getMethod();

        String rawToken = resolveToken(request);
        String token = rawToken != null ? tokenEncryptionService.decrypt(rawToken) : null;

        if (token != null) {
            try {
                if (!tokenProvider.validateToken(token)) {
                    if (isAuthRequired(path, method)) {
                        return onError(exchange, "Invalid or expired token", HttpStatus.UNAUTHORIZED);
                    }
                    // For public endpoints with invalid token, proceed unauthenticated
                    return chain.filter(exchange);
                }

                String username = tokenProvider.getUsernameFromToken(token);
                Long userId = tokenProvider.getUserIdFromToken(token);
                List<String> roles = tokenProvider.getRolesFromToken(token);

                ServerHttpRequest.Builder builder = request.mutate();
                if (username != null) {
                    builder.header("X-User-Name", username);
                }
                if (userId != null) {
                    builder.header("X-User-Id", userId.toString());
                }
                if (roles != null && !roles.isEmpty()) {
                    builder.header("X-User-Roles", String.join(",", roles));
                }

                return chain.filter(exchange.mutate().request(builder.build()).build());
            } catch (Exception e) {
                if (isAuthRequired(path, method)) {
                    return onError(exchange, "Token validation failed: " + e.getMessage(), HttpStatus.UNAUTHORIZED);
                }
                return chain.filter(exchange);
            }
        }

        // No token provided: check if authentication is mandatory
        if (isAuthRequired(path, method)) {
            return onError(exchange, "Missing or invalid Authorization header/cookie", HttpStatus.UNAUTHORIZED);
        }

        return chain.filter(exchange);
    }

    private String resolveToken(ServerHttpRequest request) {
        String authHeader = request.getHeaders().getFirst(AUTHORIZATION_HEADER);
        if (authHeader != null && authHeader.startsWith(BEARER_PREFIX)) {
            String token = authHeader.substring(BEARER_PREFIX.length()).trim();
            if (!token.isEmpty()) {
                return token;
            }
        }

        HttpCookie cookie = request.getCookies().getFirst(ACCESS_TOKEN_COOKIE_NAME);
        if (cookie != null && cookie.getValue() != null && !cookie.getValue().trim().isEmpty()) {
            return cookie.getValue().trim();
        }

        return null;
    }

    private boolean isAuthRequired(String path, HttpMethod method) {
        // Public endpoints that never require auth
        if (path.contains("/auth/register") ||
            path.contains("/auth/login") ||
            path.contains("/auth/refresh") ||
            path.contains("/auth/logout") ||
            path.contains("/api-docs") ||
            path.contains("/swagger-ui") ||
            path.contains("/actuator")) {
            return false;
        }

        // Profile endpoint requires auth
        if (path.contains("/auth/me")) {
            return true;
        }

        // All non-GET methods (POST, PUT, DELETE, PATCH) on API routes require auth
        if (!HttpMethod.GET.equals(method)) {
            return true;
        }

        // By default, GET requests (browsing posts/communities) are public
        return false;
    }

    private Mono<Void> onError(ServerWebExchange exchange, String message, HttpStatus status) {
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        return exchange.getResponse().writeWith(Mono.just(
            exchange.getResponse().bufferFactory().wrap(
                ("{\"error\": \"" + message + "\"}").getBytes()
            )
        ));
    }

    @Override
    public int getOrder() {
        return -1; // Execute before default routing filters
    }
}
