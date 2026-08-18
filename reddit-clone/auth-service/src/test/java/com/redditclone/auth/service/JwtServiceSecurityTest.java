
package com.redditclone.auth.service;

import com.redditclone.auth.config.JwtProperties;
import com.redditclone.auth.entity.User;
import com.redditclone.auth.entity.UserRole;
import com.redditclone.auth.exception.InvalidTokenException;
import com.redditclone.auth.exception.TokenExpiredException;
import com.redditclone.auth.security.UserPrincipal;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceSecurityTest {

    private JwtProperties jwtProperties;
    private JwtService jwtService;
    private UserPrincipal testUserPrincipal;

    private static final String TEST_SECRET = "super_secure_jwt_secret_key_minimum_256_bits_length_for_hmac_sha256!";

    @BeforeEach
    void setUp() throws Exception {
        // Generate RSA key pair for testing
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        KeyPair kp = kpg.generateKeyPair();
        String privPem = "-----BEGIN PRIVATE KEY-----\n" + Base64.getEncoder().encodeToString(kp.getPrivate().getEncoded()) + "\n-----END PRIVATE KEY-----";
        String pubPem = "-----BEGIN PUBLIC KEY-----\n" + Base64.getEncoder().encodeToString(kp.getPublic().getEncoded()) + "\n-----END PUBLIC KEY-----";

        jwtProperties = new JwtProperties();
        jwtProperties.setPrivateKey(privPem);
        jwtProperties.setPublicKey(pubPem);
        jwtProperties.setSecret(TEST_SECRET);
        jwtProperties.setAccessTokenExpiryMs(60000); // 1 minute
        jwtProperties.setRefreshTokenExpiryMs(300000); // 5 minutes
        jwtProperties.setIssuer("reddit-clone-auth");
        jwtProperties.setAudience("reddit-clone-api");
        jwtProperties.validateKeys();

        jwtService = new JwtService(jwtProperties);

        User user = new User();
        user.setId(42L);
        user.setUsername("alice_wonder");
        user.setEmail("alice@example.com");
        user.setRole(UserRole.USER);
        user.setAccountStatus("ACTIVE");

        testUserPrincipal = new UserPrincipal(user);
    }

    @Test
    @DisplayName("Generate access token sets correct claims with RS256, token_type ACCESS, issuer, audience, and subject")
    void testGenerateAccessToken_ValidClaims() {
        String token = jwtService.generateAccessToken(testUserPrincipal);

        assertNotNull(token);
        assertTrue(jwtService.isUseRsa());
        Claims claims = jwtService.extractAllClaims(token);

        assertEquals("alice_wonder", claims.getSubject());
        assertEquals("reddit-clone-auth", claims.getIssuer());
        assertTrue(claims.getAudience().contains("reddit-clone-api"));
        assertEquals("ACCESS", claims.get("token_type"));
        assertEquals(42L, ((Number) claims.get("userId")).longValue());
        assertNull(claims.get("email"), "Email claim should be omitted from access token");
        assertNotNull(claims.getId()); // JTI
    }

    @Test
    @DisplayName("Generate refresh token sets token_type REFRESH and subject")
    void testGenerateRefreshToken_ValidClaims() {
        String refreshToken = jwtService.generateRefreshToken(testUserPrincipal);

        assertNotNull(refreshToken);
        Claims claims = jwtService.extractAllClaims(refreshToken);

        assertEquals("alice_wonder", claims.getSubject());
        assertEquals("REFRESH", claims.get("token_type"));
        assertEquals(42L, ((Number) claims.get("userId")).longValue());
        assertNotNull(claims.getId());
    }

    @Test
    @DisplayName("Validate access token succeeds with matching UserDetails")
    void testValidateAccessToken_Success() {
        String token = jwtService.generateAccessToken(testUserPrincipal);
        assertTrue(jwtService.validateAccessToken(token, testUserPrincipal));
    }

    @Test
    @DisplayName("Security: Reject refresh token when presented as an access token")
    void testValidateAccessToken_RejectsRefreshToken() {
        String refreshToken = jwtService.generateRefreshToken(testUserPrincipal);

        // A refresh token must NEVER be valid as an access token
        assertFalse(jwtService.validateAccessToken(refreshToken, testUserPrincipal));
    }

    @Test
    @DisplayName("Security: Reject token with invalid/tampered signature")
    void testValidateToken_TamperedSignature_ThrowsInvalidTokenException() {
        String token = jwtService.generateAccessToken(testUserPrincipal);
        String tamperedToken = token.substring(0, token.lastIndexOf('.') + 1) + "tamperedSignature123456";

        assertThrows(InvalidTokenException.class, () -> jwtService.extractAllClaims(tamperedToken));
        assertFalse(jwtService.validateAccessToken(tamperedToken, testUserPrincipal));
    }

    @Test
    @DisplayName("Security: Reject token signed with a different key")
    void testValidateToken_DifferentSecretKey_Throws() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        KeyPair otherKp = kpg.generateKeyPair();

        String forgedToken = Jwts.builder()
            .claim("token_type", "ACCESS")
            .subject("alice_wonder")
            .issuedAt(new Date())
            .expiration(new Date(System.currentTimeMillis() + 60000))
            .signWith(otherKp.getPrivate(), Jwts.SIG.RS256)
            .compact();

        assertThrows(InvalidTokenException.class, () -> jwtService.extractAllClaims(forgedToken));
        assertFalse(jwtService.validateAccessToken(forgedToken, testUserPrincipal));
    }

    @Test
    @DisplayName("Security: Reject weak secret key when in HS256 mode")
    void testSecretKey_TooShort_ThrowsIllegalArgumentException() {
        JwtProperties weakProperties = new JwtProperties();
        weakProperties.setSecret("too_short_key");
        assertThrows(IllegalArgumentException.class, weakProperties::validateKeys);
    }
}
