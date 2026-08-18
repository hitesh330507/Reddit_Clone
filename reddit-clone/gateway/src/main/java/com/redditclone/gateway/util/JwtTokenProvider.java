package com.redditclone.gateway.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.PublicKey;
import java.util.List;

@Component
public class JwtTokenProvider {
    public static final String CLAIM_TOKEN_TYPE = "token_type";
    public static final String TOKEN_TYPE_ACCESS = "ACCESS";

    @Value("${jwt.public-key:}")
    private String publicKeyPem;

    @Value("${jwt.secret:reddit_clone_jwt_secret_key_very_long_string_at_least_256_bits_for_HS256_algorithm_minimum_requirement}")
    private String secret;

    private PublicKey publicKey;
    private SecretKey hmacSecretKey;
    private boolean useRsa;

    @PostConstruct
    public void init() {
        if (publicKeyPem != null && !publicKeyPem.isBlank()) {
            this.publicKey = RsaKeyUtils.parsePublicKey(publicKeyPem);
            this.useRsa = true;
        } else {
            this.hmacSecretKey = parseHmacKey(secret);
            this.useRsa = false;
        }
    }

    public boolean validateToken(String token) {
        try {
            Claims claims = extractAllClaims(token);
            String tokenType = claims.get(CLAIM_TOKEN_TYPE, String.class);
            // Strict token type check: only ACCESS tokens can authenticate gateway requests
            return TOKEN_TYPE_ACCESS.equals(tokenType);
        } catch (Exception e) {
            return false;
        }
    }

    public String getUsernameFromToken(String token) {
        try {
            return extractAllClaims(token).getSubject();
        } catch (Exception e) {
            return null;
        }
    }

    public Long getUserIdFromToken(String token) {
        try {
            Claims claims = extractAllClaims(token);
            Object userIdObj = claims.get("userId");
            if (userIdObj instanceof Number) {
                return ((Number) userIdObj).longValue();
            } else if (userIdObj instanceof String) {
                return Long.parseLong((String) userIdObj);
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    public List<String> getRolesFromToken(String token) {
        try {
            Claims claims = extractAllClaims(token);
            Object rolesObj = claims.get("roles");
            if (rolesObj instanceof List<?> list) {
                return list.stream().map(Object::toString).toList();
            }
            return List.of();
        } catch (Exception e) {
            return List.of();
        }
    }

    private Claims extractAllClaims(String token) throws JwtException {
        var parserBuilder = Jwts.parser();
        if (useRsa) {
            parserBuilder.verifyWith(publicKey);
        } else {
            parserBuilder.verifyWith(hmacSecretKey);
        }
        return parserBuilder
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }

    private SecretKey parseHmacKey(String secret) {
        if (secret == null || secret.isBlank()) {
            return null;
        }
        try {
            byte[] keyBytes = Decoders.BASE64.decode(secret);
            if (keyBytes.length >= 32) {
                return Keys.hmacShaKeyFor(keyBytes);
            }
        } catch (Exception ignored) {
            // Fallback to UTF-8
        }
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
