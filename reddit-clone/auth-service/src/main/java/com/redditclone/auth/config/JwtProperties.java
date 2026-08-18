package com.redditclone.auth.config;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.nio.charset.StandardCharsets;

@Validated
@ConfigurationProperties(prefix = "jwt")
public class JwtProperties {
    private String secret;
    private String privateKey;
    private String publicKey;
    private String algorithm = "RS256";

    private long accessTokenExpiryMs = 3600000;  // 1 hour
    private long refreshTokenExpiryMs = 604800000;  // 7 days
    private String issuer = "reddit-clone-auth";
    private String audience = "reddit-clone-api";
    private boolean cookieSecure = false;
    private String cookieSameSite = "Lax";
    private String cookieDomain;

    @PostConstruct
    public void validateKeys() {
        if ((privateKey != null && !privateKey.isBlank()) || (publicKey != null && !publicKey.isBlank())) {
            // RS256 mode
            if (privateKey == null || privateKey.isBlank()) {
                throw new IllegalArgumentException("JWT private key must be provided when using RSA algorithm");
            }
            if (publicKey == null || publicKey.isBlank()) {
                throw new IllegalArgumentException("JWT public key must be provided when using RSA algorithm");
            }
        } else {
            // Fallback HS256 mode
            if (secret == null || secret.trim().isEmpty()) {
                throw new IllegalArgumentException("JWT secret key or RSA keys must not be empty");
            }
            byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
            if (keyBytes.length < 32) {
                throw new IllegalArgumentException("JWT secret key must be at least 256 bits (32 bytes) long for HS256 security");
            }
        }
    }

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public String getPrivateKey() {
        return privateKey;
    }

    public void setPrivateKey(String privateKey) {
        this.privateKey = privateKey;
    }

    public String getPublicKey() {
        return publicKey;
    }

    public void setPublicKey(String publicKey) {
        this.publicKey = publicKey;
    }

    public String getAlgorithm() {
        return algorithm;
    }

    public void setAlgorithm(String algorithm) {
        this.algorithm = algorithm;
    }

    public long getAccessTokenExpiryMs() {
        return accessTokenExpiryMs;
    }

    public void setAccessTokenExpiryMs(long accessTokenExpiryMs) {
        this.accessTokenExpiryMs = accessTokenExpiryMs;
    }

    public long getRefreshTokenExpiryMs() {
        return refreshTokenExpiryMs;
    }

    public void setRefreshTokenExpiryMs(long refreshTokenExpiryMs) {
        this.refreshTokenExpiryMs = refreshTokenExpiryMs;
    }

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }

    public String getAudience() {
        return audience;
    }

    public void setAudience(String audience) {
        this.audience = audience;
    }

    public boolean isCookieSecure() {
        return cookieSecure;
    }

    public void setCookieSecure(boolean cookieSecure) {
        this.cookieSecure = cookieSecure;
    }

    public String getCookieSameSite() {
        return cookieSameSite;
    }

    public void setCookieSameSite(String cookieSameSite) {
        this.cookieSameSite = cookieSameSite;
    }

    public String getCookieDomain() {
        return cookieDomain;
    }

    public void setCookieDomain(String cookieDomain) {
        this.cookieDomain = cookieDomain;
    }
}
