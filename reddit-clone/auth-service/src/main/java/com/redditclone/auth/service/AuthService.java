package com.redditclone.auth.service;

import com.redditclone.auth.config.JwtProperties;
import com.redditclone.auth.dto.*;
import com.redditclone.auth.entity.User;
import com.redditclone.auth.entity.UserRole;
import com.redditclone.auth.exception.*;
import com.redditclone.auth.repository.UserRepository;
import com.redditclone.auth.security.TokenEncryptionService;
import com.redditclone.auth.security.UserPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class AuthService {
    private static final Logger logger = LoggerFactory.getLogger(AuthService.class);

    public static final String REFRESH_TOKEN_PREFIX = "auth:refresh:";
    public static final String USER_TOKENS_PREFIX = "auth:user:";
    public static final String REVOKED_TOKEN_PREFIX = "auth:revoked:";

    private final UserRepository userRepository;
    private final StringRedisTemplate redisTemplate;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final TokenEncryptionService tokenEncryptionService;

    public AuthService(
        UserRepository userRepository,
        StringRedisTemplate redisTemplate,
        PasswordEncoder passwordEncoder,
        AuthenticationManager authenticationManager,
        JwtService jwtService,
        JwtProperties jwtProperties,
        TokenEncryptionService tokenEncryptionService
    ) {
        this.userRepository = userRepository;
        this.redisTemplate = redisTemplate;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
        this.tokenEncryptionService = tokenEncryptionService;
    }

    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new UserAlreadyExistsException("Username '" + request.username() + "' already exists");
        }
        if (userRepository.existsByEmail(request.email())) {
            throw new UserAlreadyExistsException("Email '" + request.email() + "' already exists");
        }

        User user = new User();
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(UserRole.USER);
        user.setAccountStatus("ACTIVE");

        User savedUser = userRepository.save(user);
        logger.info("User registered: {}", savedUser.getUsername());

        UserPrincipal userDetails = new UserPrincipal(savedUser);
        String accessToken = jwtService.generateAccessToken(userDetails);
        String refreshToken = jwtService.generateRefreshToken(userDetails);

        // Store SHA-256 hash of refresh token in Redis
        saveHashedRefreshToken(refreshToken, savedUser.getId());

        return new AuthResponse(
            savedUser.getId(),
            accessToken,
            refreshToken,
            "Bearer",
            jwtProperties.getAccessTokenExpiryMs(),
            savedUser.getUsername(),
            savedUser.getEmail(),
            List.of("ROLE_" + savedUser.getRole().name())
        );
    }

    public AuthResponse login(LoginRequest request) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password())
            );

            UserPrincipal userDetails = (UserPrincipal) authentication.getPrincipal();
            User user = userDetails.getUser();

            String accessToken = jwtService.generateAccessToken(userDetails);
            String refreshToken = jwtService.generateRefreshToken(userDetails);

            // Store SHA-256 hash of refresh token in Redis
            saveHashedRefreshToken(refreshToken, user.getId());

            logger.info("User logged in: {}", user.getUsername());

            return new AuthResponse(
                user.getId(),
                accessToken,
                refreshToken,
                "Bearer",
                jwtProperties.getAccessTokenExpiryMs(),
                user.getUsername(),
                user.getEmail(),
                List.of("ROLE_" + user.getRole().name())
            );
        } catch (AuthenticationException e) {
            logger.warn("Login failed for user: {}", request.username());
            throw new InvalidCredentialsException("Invalid username or password");
        }
    }

    public AuthResponse refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.trim().isEmpty()) {
            throw new InvalidTokenException("Refresh token is required");
        }

        // Validate JWT claims and ensure type is REFRESH
        jwtService.validateRefreshToken(refreshToken);

        String tokenHash = hashToken(refreshToken);

        // Check if token was already revoked (Token Reuse Detection!)
        Boolean isRevoked = redisTemplate.hasKey(REVOKED_TOKEN_PREFIX + tokenHash);
        if (Boolean.TRUE.equals(isRevoked)) {
            // OAuth 2.0 Security BCP: Token reuse detected!
            Long userId = jwtService.extractUserId(refreshToken);
            if (userId != null) {
                revokeAllUserTokens(userId);
            }
            logger.warn("SECURITY ALERT: Revoked refresh token reuse detected for userId {}. Revoked all active sessions.", userId);
            throw new RefreshTokenExpiredException("Security violation: Token reuse detected. All sessions revoked.");
        }

        String userIdStr = redisTemplate.opsForValue().get(REFRESH_TOKEN_PREFIX + tokenHash);
        if (userIdStr == null) {
            throw new RefreshTokenExpiredException("Refresh token not found or expired");
        }

        Long userId = Long.parseLong(userIdStr);
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new UserNotFoundException("User not found"));

        // Revoke the old refresh token (Single Use / Token Rotation)
        redisTemplate.delete(REFRESH_TOKEN_PREFIX + tokenHash);
        redisTemplate.opsForSet().remove(USER_TOKENS_PREFIX + userId, tokenHash);

        // Record old token as revoked in Redis for token reuse detection window
        long expiryMs = jwtProperties.getRefreshTokenExpiryMs();
        redisTemplate.opsForValue().set(
            REVOKED_TOKEN_PREFIX + tokenHash,
            "revoked",
            Duration.ofMillis(expiryMs)
        );

        // Generate new token pair
        UserPrincipal userDetails = new UserPrincipal(user);
        String newAccessToken = jwtService.generateAccessToken(userDetails);
        String newRefreshToken = jwtService.generateRefreshToken(userDetails);

        // Save new hashed refresh token in Redis
        saveHashedRefreshToken(newRefreshToken, user.getId());

        logger.info("Token refreshed for user: {}", user.getUsername());

        return new AuthResponse(
            user.getId(),
            newAccessToken,
            newRefreshToken,
            "Bearer",
            jwtProperties.getAccessTokenExpiryMs(),
            user.getUsername(),
            user.getEmail(),
            List.of("ROLE_" + user.getRole().name())
        );
    }

    public LogoutResponse logout(String refreshToken, String currentUsername) {
        if (refreshToken != null && !refreshToken.trim().isEmpty()) {
            try {
                String tokenHash = hashToken(refreshToken);
                String userIdStr = redisTemplate.opsForValue().get(REFRESH_TOKEN_PREFIX + tokenHash);
                redisTemplate.delete(REFRESH_TOKEN_PREFIX + tokenHash);
                if (userIdStr != null) {
                    redisTemplate.opsForSet().remove(USER_TOKENS_PREFIX + userIdStr, tokenHash);
                }
                // Mark as explicitly revoked
                long expiryMs = jwtProperties.getRefreshTokenExpiryMs();
                redisTemplate.opsForValue().set(
                    REVOKED_TOKEN_PREFIX + tokenHash,
                    "revoked",
                    Duration.ofMillis(expiryMs)
                );
            } catch (Exception e) {
                logger.debug("Error revoking token by hash: {}", e.getMessage());
            }
        }

        if (currentUsername != null && !currentUsername.trim().isEmpty()) {
            userRepository.findByUsername(currentUsername).ifPresent(user -> {
                revokeAllUserTokens(user.getId());
            });
        }

        String username = currentUsername != null ? currentUsername : "user";
        logger.info("User logged out: {}", username);
        return new LogoutResponse("Logged out successfully", username);
    }

    public void revokeAllUserTokens(Long userId) {
        String userTokensKey = USER_TOKENS_PREFIX + userId;
        Set<String> activeHashes = redisTemplate.opsForSet().members(userTokensKey);
        if (activeHashes != null && !activeHashes.isEmpty()) {
            List<String> tokenKeys = activeHashes.stream()
                .map(hash -> REFRESH_TOKEN_PREFIX + hash)
                .toList();
            redisTemplate.delete(tokenKeys);
        }
        redisTemplate.delete(userTokensKey);
    }

    public UserResponse getCurrentUser(String username) {
        User user = userRepository.findByUsername(username)
            .orElseThrow(() -> new UserNotFoundException("User not found"));

        return new UserResponse(
            user.getId(),
            user.getUsername(),
            user.getEmail(),
            List.of("ROLE_" + user.getRole().name()),
            user.getCreatedAt()
        );
    }

    public String encryptToken(String token) {
        return tokenEncryptionService.encrypt(token);
    }

    public String decryptToken(String decryptToken) {
        return tokenEncryptionService.decrypt(decryptToken);
    }

    public static String hashToken(String token) {
        if (token == null) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encodedHash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder(2 * encodedHash.length);
            for (byte b : encodedHash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }

    private void saveHashedRefreshToken(String refreshToken, Long userId) {
        String tokenHash = hashToken(refreshToken);
        long expiryMs = jwtProperties.getRefreshTokenExpiryMs();
        Duration ttl = Duration.ofMillis(expiryMs);

        // 1. Store tokenHash -> userId with TTL in Redis
        redisTemplate.opsForValue().set(REFRESH_TOKEN_PREFIX + tokenHash, String.valueOf(userId), ttl);

        // 2. Add tokenHash to user's set of active tokens in Redis with TTL
        String userTokensKey = USER_TOKENS_PREFIX + userId;
        redisTemplate.opsForSet().add(userTokensKey, tokenHash);
        redisTemplate.expire(userTokensKey, ttl);
    }
}
