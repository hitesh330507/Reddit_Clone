package com.redditclone.auth.security;

import com.redditclone.auth.config.JwtProperties;
import com.redditclone.auth.exception.InvalidTokenException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TokenEncryptionServiceTest {

    private TokenEncryptionService tokenEncryptionService;

    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setSecret("test_encryption_secret_key_minimum_256_bits_length_secure!");
        tokenEncryptionService = new TokenEncryptionService(jwtProperties);
    }

    @Test
    @DisplayName("Encrypt and decrypt roundtrip restores original token")
    void testEncryptDecrypt_Roundtrip() {
        String plainToken = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJhbGljZSJ9.signature";
        String encrypted = tokenEncryptionService.encrypt(plainToken);

        assertNotNull(encrypted);
        assertNotEquals(plainToken, encrypted);

        String decrypted = tokenEncryptionService.decrypt(encrypted);
        assertEquals(plainToken, decrypted);
    }

    @Test
    @DisplayName("Encryption produces different ciphertexts for identical plaintext due to random IVs")
    void testEncrypt_RandomIVs() {
        String plainToken = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJhbGljZSJ9.signature";
        String enc1 = tokenEncryptionService.encrypt(plainToken);
        String enc2 = tokenEncryptionService.encrypt(plainToken);

        assertNotEquals(enc1, enc2);
        assertEquals(tokenEncryptionService.decrypt(enc1), tokenEncryptionService.decrypt(enc2));
    }

    @Test
    @DisplayName("Security: Tampered encrypted token fails authentication tag check")
    void testDecrypt_TamperedCiphertext_Throws() {
        String plainToken = "my_sensitive_token_payload";
        String encrypted = tokenEncryptionService.encrypt(plainToken);

        // Tamper with one character in the ciphertext
        char lastChar = encrypted.charAt(encrypted.length() - 1);
        char replacedChar = (lastChar == 'A') ? 'B' : 'A';
        String tampered = encrypted.substring(0, encrypted.length() - 1) + replacedChar;

        assertThrows(InvalidTokenException.class, () -> tokenEncryptionService.decrypt(tampered));
    }

    @Test
    @DisplayName("Security: Truncated or invalid Base64 throws InvalidTokenException")
    void testDecrypt_InvalidFormat_Throws() {
        assertThrows(InvalidTokenException.class, () -> tokenEncryptionService.decrypt("enc_short"));
    }

    @Test
    @DisplayName("Security: Plain token without enc_ prefix is passed through directly")
    void testDecrypt_PlainToken_PassThrough() {
        String plainToken = "eyJhbGciOiJIUzI1NiJ9.header.signature";
        assertEquals(plainToken, tokenEncryptionService.decrypt(plainToken));
    }
}
