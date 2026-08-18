package com.redditclone.gateway.util;

import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JwtTokenProviderTest {

    private JwtTokenProvider tokenProvider;
    private KeyPair keyPair;

    @BeforeEach
    void setUp() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        keyPair = kpg.generateKeyPair();
        String pubPem = "-----BEGIN PUBLIC KEY-----\n" + Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded()) + "\n-----END PUBLIC KEY-----";

        tokenProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(tokenProvider, "publicKeyPem", pubPem);
        tokenProvider.init();
    }

    @Test
    @DisplayName("Valid RS256 access token passes validation and extracts subject and userId")
    void testValidateToken_Success() {
        String token = Jwts.builder()
            .claim("token_type", "ACCESS")
            .claim("userId", 55L)
            .claim("roles", List.of("ROLE_USER"))
            .subject("gateway_user")
            .issuedAt(new Date())
            .expiration(new Date(System.currentTimeMillis() + 60000))
            .signWith(keyPair.getPrivate(), Jwts.SIG.RS256)
            .compact();

        assertTrue(tokenProvider.validateToken(token));
        assertEquals("gateway_user", tokenProvider.getUsernameFromToken(token));
        assertEquals(55L, tokenProvider.getUserIdFromToken(token));
        assertEquals(List.of("ROLE_USER"), tokenProvider.getRolesFromToken(token));
    }

    @Test
    @DisplayName("Security: Reject refresh token when used on gateway protected routes")
    void testValidateToken_RejectsRefreshToken() {
        String refreshToken = Jwts.builder()
            .claim("token_type", "REFRESH")
            .claim("userId", 55L)
            .subject("gateway_user")
            .issuedAt(new Date())
            .expiration(new Date(System.currentTimeMillis() + 60000))
            .signWith(keyPair.getPrivate(), Jwts.SIG.RS256)
            .compact();

        assertFalse(tokenProvider.validateToken(refreshToken));
    }

    @Test
    @DisplayName("Security: Reject expired token")
    void testValidateToken_Expired() {
        String expiredToken = Jwts.builder()
            .claim("token_type", "ACCESS")
            .subject("gateway_user")
            .issuedAt(new Date(System.currentTimeMillis() - 100000))
            .expiration(new Date(System.currentTimeMillis() - 1000))
            .signWith(keyPair.getPrivate(), Jwts.SIG.RS256)
            .compact();

        assertFalse(tokenProvider.validateToken(expiredToken));
    }

    @Test
    @DisplayName("Security: Reject tampered signature")
    void testValidateToken_TamperedSignature() {
        String token = Jwts.builder()
            .claim("token_type", "ACCESS")
            .subject("gateway_user")
            .issuedAt(new Date())
            .expiration(new Date(System.currentTimeMillis() + 60000))
            .signWith(keyPair.getPrivate(), Jwts.SIG.RS256)
            .compact();

        String tampered = token.substring(0, token.lastIndexOf('.') + 1) + "forgedSig";
        assertFalse(tokenProvider.validateToken(tampered));
    }
}
