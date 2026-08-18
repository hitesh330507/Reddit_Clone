package com.redditclone.auth.service;

import com.redditclone.auth.config.JwtProperties;
import com.redditclone.auth.exception.InvalidTokenException;
import com.redditclone.auth.exception.TokenExpiredException;
import com.redditclone.auth.security.RsaKeyUtils;
import com.redditclone.auth.security.UserPrincipal;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class JwtService {
    public static final String CLAIM_TOKEN_TYPE = "token_type";
    public static final String TOKEN_TYPE_ACCESS = "ACCESS";
    public static final String TOKEN_TYPE_REFRESH = "REFRESH";

    private final JwtProperties jwtProperties;
    private final PrivateKey privateKey;
    private final PublicKey publicKey;
    private final SecretKey hmacSecretKey;
    private final boolean useRsa;

    public JwtService(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
        if (jwtProperties.getPrivateKey() != null && !jwtProperties.getPrivateKey().isBlank()) {
            this.privateKey = RsaKeyUtils.parsePrivateKey(jwtProperties.getPrivateKey());
            this.publicKey = RsaKeyUtils.parsePublicKey(jwtProperties.getPublicKey());
            this.hmacSecretKey = null;
            this.useRsa = true;
        } else {
            this.privateKey = null;
            this.publicKey = null;
            this.hmacSecretKey = parseHmacKey(jwtProperties.getSecret());
            this.useRsa = false;
        }
    }

    public String generateAccessToken(UserDetails userDetails) {
        Instant now = Instant.now();
        Instant expiration = now.plusMillis(jwtProperties.getAccessTokenExpiryMs());
        Map<String, Object> claims = new HashMap<>();
        claims.put(CLAIM_TOKEN_TYPE, TOKEN_TYPE_ACCESS);
        claims.put("roles", userDetails.getAuthorities()
            .stream()
            .map(auth -> auth.getAuthority())
            .toList());

        if (userDetails instanceof UserPrincipal principal && principal.getUserId() != null) {
            claims.put("userId", principal.getUserId());
        }

        var builder = Jwts.builder()
            .claims(claims)
            .id(UUID.randomUUID().toString())
            .subject(userDetails.getUsername())
            .issuer(jwtProperties.getIssuer())
            .audience().add(jwtProperties.getAudience()).and()
            .issuedAt(Date.from(now))
            .expiration(Date.from(expiration));

        if (useRsa) {
            return builder.signWith(privateKey, Jwts.SIG.RS256).compact();
        } else {
            return builder.signWith(hmacSecretKey, Jwts.SIG.HS256).compact();
        }
    }

    public String generateRefreshToken(UserDetails userDetails) {
        Instant now = Instant.now();
        Instant expiration = now.plusMillis(jwtProperties.getRefreshTokenExpiryMs());
        Map<String, Object> claims = new HashMap<>();
        claims.put(CLAIM_TOKEN_TYPE, TOKEN_TYPE_REFRESH);

        if (userDetails instanceof UserPrincipal principal && principal.getUserId() != null) {
            claims.put("userId", principal.getUserId());
        }

        var builder = Jwts.builder()
            .claims(claims)
            .id(UUID.randomUUID().toString())
            .subject(userDetails.getUsername())
            .issuer(jwtProperties.getIssuer())
            .audience().add(jwtProperties.getIssuer()).and()
            .issuedAt(Date.from(now))
            .expiration(Date.from(expiration));

        if (useRsa) {
            return builder.signWith(privateKey, Jwts.SIG.RS256).compact();
        } else {
            return builder.signWith(hmacSecretKey, Jwts.SIG.HS256).compact();
        }
    }

    public boolean validateToken(String token, UserDetails userDetails) {
        return validateAccessToken(token, userDetails);
    }

    public boolean validateAccessToken(String token, UserDetails userDetails) {
        try {
            Claims claims = extractAllClaims(token);
            String tokenType = claims.get(CLAIM_TOKEN_TYPE, String.class);
            if (!TOKEN_TYPE_ACCESS.equals(tokenType)) {
                return false;
            }
            return !isTokenExpired(claims) && userDetails.getUsername().equals(claims.getSubject());
        } catch (Exception e) {
            return false;
        }
    }

    public Claims validateRefreshToken(String token) {
        Claims claims = extractAllClaims(token);
        String tokenType = claims.get(CLAIM_TOKEN_TYPE, String.class);
        if (!TOKEN_TYPE_REFRESH.equals(tokenType)) {
            throw new InvalidTokenException("Invalid token type: expected refresh token");
        }
        if (isTokenExpired(claims)) {
            throw new TokenExpiredException("Refresh token expired");
        }
        return claims;
    }

    public String extractUsername(String token) {
        return extractAllClaims(token).getSubject();
    }

    public String extractTokenType(String token) {
        return extractAllClaims(token).get(CLAIM_TOKEN_TYPE, String.class);
    }

    public Long extractUserId(String token) {
        Object userId = extractAllClaims(token).get("userId");
        if (userId instanceof Number num) {
            return num.longValue();
        } else if (userId instanceof String str) {
            return Long.parseLong(str);
        }
        return null;
    }

    public Claims extractAllClaims(String token) {
        try {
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
        } catch (ExpiredJwtException e) {
            throw new TokenExpiredException("Token expired", e);
        } catch (JwtException | IllegalArgumentException e) {
            throw new InvalidTokenException("Invalid or malformed token", e);
        }
    }

    public boolean isTokenExpired(String token) {
        return isTokenExpired(extractAllClaims(token));
    }

    public PublicKey getPublicKey() {
        return publicKey;
    }

    public boolean isUseRsa() {
        return useRsa;
    }

    private boolean isTokenExpired(Claims claims) {
        Date expiration = claims.getExpiration();
        return expiration == null || expiration.before(new Date());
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
