package com.redditclone.auth.service;

import com.redditclone.auth.config.JwtProperties;
import com.redditclone.auth.dto.AuthResponse;
import com.redditclone.auth.dto.LoginRequest;
import com.redditclone.auth.dto.LogoutResponse;
import com.redditclone.auth.dto.RegisterRequest;
import com.redditclone.auth.entity.User;
import com.redditclone.auth.entity.UserRole;
import com.redditclone.auth.exception.RefreshTokenExpiredException;
import com.redditclone.auth.repository.UserRepository;
import com.redditclone.auth.security.TokenEncryptionService;
import com.redditclone.auth.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceSecurityTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private SetOperations<String, String> setOperations;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    @Mock
    private JwtProperties jwtProperties;

    @Mock
    private TokenEncryptionService tokenEncryptionService;

    @InjectMocks
    private AuthService authService;

    private User testUser;
    private UserPrincipal testUserPrincipal;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        lenient().when(redisTemplate.opsForSet()).thenReturn(setOperations);

        testUser = new User();
        testUser.setId(10L);
        testUser.setUsername("bob_builder");
        testUser.setEmail("bob@example.com");
        testUser.setPasswordHash("hashed_pw");
        testUser.setRole(UserRole.USER);
        testUser.setAccountStatus("ACTIVE");

        testUserPrincipal = new UserPrincipal(testUser);
    }

    @Test
    @DisplayName("Security: Refresh tokens are stored SHA-256 hashed in Redis with TTL on login")
    void testLogin_StoresHashedRefreshTokenInRedis() {
        LoginRequest request = new LoginRequest("bob_builder", "secretPass123");
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(testUserPrincipal);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(authentication);

        when(jwtService.generateAccessToken(testUserPrincipal)).thenReturn("mock_access_token");
        when(jwtService.generateRefreshToken(testUserPrincipal)).thenReturn("raw_refresh_token_123");
        when(jwtProperties.getAccessTokenExpiryMs()).thenReturn(3600000L);
        when(jwtProperties.getRefreshTokenExpiryMs()).thenReturn(604800000L);

        AuthResponse response = authService.login(request);

        assertNotNull(response);
        assertEquals("bob_builder", response.username());

        String expectedHash = AuthService.hashToken("raw_refresh_token_123");
        String expectedKey = AuthService.REFRESH_TOKEN_PREFIX + expectedHash;

        // Verify token saved in Redis with TTL
        verify(valueOperations).set(eq(expectedKey), eq("10"), eq(Duration.ofMillis(604800000L)));
        verify(setOperations).add(eq(AuthService.USER_TOKENS_PREFIX + "10"), eq(expectedHash));
    }

    @Test
    @DisplayName("Security: Successful refresh rotates token in Redis, invalidates old token, and stores new hash")
    void testRefresh_Success_RotatesTokenInRedis() {
        String oldRawToken = "old_valid_refresh_token";
        String oldHash = AuthService.hashToken(oldRawToken);
        String oldKey = AuthService.REFRESH_TOKEN_PREFIX + oldHash;

        when(redisTemplate.hasKey(AuthService.REVOKED_TOKEN_PREFIX + oldHash)).thenReturn(false);
        when(valueOperations.get(oldKey)).thenReturn("10");
        when(userRepository.findById(10L)).thenReturn(Optional.of(testUser));
        when(jwtService.generateAccessToken(any(UserPrincipal.class))).thenReturn("new_access_token");
        when(jwtService.generateRefreshToken(any(UserPrincipal.class))).thenReturn("new_raw_refresh_token");
        when(jwtProperties.getAccessTokenExpiryMs()).thenReturn(3600000L);
        when(jwtProperties.getRefreshTokenExpiryMs()).thenReturn(604800000L);

        AuthResponse response = authService.refresh(oldRawToken);

        assertNotNull(response);
        assertEquals("new_access_token", response.accessToken());
        assertEquals("new_raw_refresh_token", response.refreshToken());

        // Old token must be deleted from active tokens
        verify(redisTemplate).delete(oldKey);
        verify(setOperations).remove(AuthService.USER_TOKENS_PREFIX + "10", oldHash);

        // Old token must be marked as revoked for token reuse detection window
        verify(valueOperations).set(eq(AuthService.REVOKED_TOKEN_PREFIX + oldHash), eq("revoked"), eq(Duration.ofMillis(604800000L)));

        // New token hash must be saved in Redis
        String newExpectedHash = AuthService.hashToken("new_raw_refresh_token");
        verify(valueOperations).set(eq(AuthService.REFRESH_TOKEN_PREFIX + newExpectedHash), eq("10"), eq(Duration.ofMillis(604800000L)));
    }

    @Test
    @DisplayName("Security: Token reuse attack immediately revokes ALL active sessions for user in Redis")
    void testRefresh_ReusedRevokedToken_RevokesAllUserSessionsInRedis() {
        String reusedToken = "compromised_reused_refresh_token";
        String tokenHash = AuthService.hashToken(reusedToken);

        // Redis has key indicating token was already revoked
        when(redisTemplate.hasKey(AuthService.REVOKED_TOKEN_PREFIX + tokenHash)).thenReturn(true);
        when(jwtService.extractUserId(reusedToken)).thenReturn(10L);
        when(setOperations.members(AuthService.USER_TOKENS_PREFIX + "10")).thenReturn(Set.of("other_active_hash"));

        // Reusing revoked token must throw security violation exception
        assertThrows(RefreshTokenExpiredException.class, () -> authService.refresh(reusedToken));

        // All active tokens must have been revoked in Redis
        verify(redisTemplate).delete(List.of(AuthService.REFRESH_TOKEN_PREFIX + "other_active_hash"));
        verify(redisTemplate).delete(AuthService.USER_TOKENS_PREFIX + "10");
    }

    @Test
    @DisplayName("Logout revokes the refresh token hash and user sessions in Redis")
    void testLogout_RevokesTokenInRedis() {
        String rawToken = "my_refresh_token";
        String tokenHash = AuthService.hashToken(rawToken);

        when(valueOperations.get(AuthService.REFRESH_TOKEN_PREFIX + tokenHash)).thenReturn("10");
        when(userRepository.findByUsername("bob_builder")).thenReturn(Optional.of(testUser));
        when(setOperations.members(AuthService.USER_TOKENS_PREFIX + "10")).thenReturn(Set.of(tokenHash));

        LogoutResponse response = authService.logout(rawToken, "bob_builder");

        assertNotNull(response);
        assertEquals("bob_builder", response.username());

        verify(redisTemplate).delete(AuthService.REFRESH_TOKEN_PREFIX + tokenHash);
        verify(redisTemplate).delete(AuthService.USER_TOKENS_PREFIX + "10");
    }
}
