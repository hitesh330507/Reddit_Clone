package com.redditclone.gateway.filter;

import com.redditclone.gateway.util.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.redditclone.gateway.util.TokenEncryptionService;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationGatewayFilterTest {

    @Mock
    private JwtTokenProvider tokenProvider;

    @Mock
    private TokenEncryptionService tokenEncryptionService;

    @Mock
    private GatewayFilterChain filterChain;

    @InjectMocks
    private JwtAuthenticationGatewayFilter gatewayFilter;

    @BeforeEach
    void setUp() {
        lenient().when(filterChain.filter(any(ServerWebExchange.class))).thenReturn(Mono.empty());
        lenient().when(tokenEncryptionService.decrypt(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    @DisplayName("Filter extracts token from Authorization header and attaches downstream user headers")
    void testFilter_AuthorizationHeader_Success() {
        MockServerHttpRequest request = MockServerHttpRequest
            .method(HttpMethod.POST, "/api/v1/posts")
            .header(HttpHeaders.AUTHORIZATION, "Bearer valid_access_token")
            .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        when(tokenProvider.validateToken("valid_access_token")).thenReturn(true);
        when(tokenProvider.getUsernameFromToken("valid_access_token")).thenReturn("charlie");
        when(tokenProvider.getUserIdFromToken("valid_access_token")).thenReturn(101L);
        when(tokenProvider.getRolesFromToken("valid_access_token")).thenReturn(List.of("ROLE_USER"));

        gatewayFilter.filter(exchange, filterChain).block();

        verify(filterChain).filter(argThat(ex -> {
            HttpHeaders headers = ex.getRequest().getHeaders();
            return "charlie".equals(headers.getFirst("X-User-Name")) &&
                   "101".equals(headers.getFirst("X-User-Id")) &&
                   "ROLE_USER".equals(headers.getFirst("X-User-Roles"));
        }));
    }

    @Test
    @DisplayName("Filter extracts token from HttpOnly cookie and attaches downstream user headers")
    void testFilter_Cookie_Success() {
        MockServerHttpRequest request = MockServerHttpRequest
            .method(HttpMethod.POST, "/api/v1/posts")
            .cookie(new HttpCookie(JwtAuthenticationGatewayFilter.ACCESS_TOKEN_COOKIE_NAME, "cookie_access_token"))
            .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        when(tokenProvider.validateToken("cookie_access_token")).thenReturn(true);
        when(tokenProvider.getUsernameFromToken("cookie_access_token")).thenReturn("dave");
        when(tokenProvider.getUserIdFromToken("cookie_access_token")).thenReturn(102L);

        gatewayFilter.filter(exchange, filterChain).block();

        verify(filterChain).filter(argThat(ex -> {
            HttpHeaders headers = ex.getRequest().getHeaders();
            return "dave".equals(headers.getFirst("X-User-Name")) &&
                   "102".equals(headers.getFirst("X-User-Id"));
        }));
    }

    @Test
    @DisplayName("Security: Protected route returns 401 Unauthorized when token is missing")
    void testFilter_MissingToken_ProtectedRoute_Returns401() {
        MockServerHttpRequest request = MockServerHttpRequest
            .method(HttpMethod.POST, "/api/v1/posts")
            .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        gatewayFilter.filter(exchange, filterChain).block();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        verify(filterChain, never()).filter(any());
    }

    @Test
    @DisplayName("Security: Public route succeeds without token")
    void testFilter_PublicRoute_AllowsAnonymous() {
        MockServerHttpRequest request = MockServerHttpRequest
            .method(HttpMethod.GET, "/api/v1/posts/123")
            .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        gatewayFilter.filter(exchange, filterChain).block();

        verify(filterChain).filter(any());
    }
}
