package com.redditclone.auth.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.redditclone.auth.config.JwtProperties;
import com.redditclone.auth.config.SecurityConfig;
import com.redditclone.auth.dto.AuthResponse;
import com.redditclone.auth.dto.LoginRequest;
import com.redditclone.auth.dto.LogoutResponse;
import com.redditclone.auth.security.CookieUtils;
import com.redditclone.auth.security.CustomAccessDeniedHandler;
import com.redditclone.auth.security.CustomAuthenticationEntryPoint;
import com.redditclone.auth.security.JwtAuthenticationFilter;
import com.redditclone.auth.service.AuthService;
import com.redditclone.auth.service.JwtService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.redditclone.auth.security.TokenEncryptionService;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, CustomAuthenticationEntryPoint.class, CustomAccessDeniedHandler.class})
class AuthControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AuthService authService;

    @MockBean
    private JwtProperties jwtProperties;

    @MockBean
    private JwtService jwtService;

    @MockBean
    private UserDetailsService userDetailsService;

    @MockBean
    private TokenEncryptionService tokenEncryptionService;

    @BeforeEach
    void setUp() {
        when(jwtProperties.getAccessTokenExpiryMs()).thenReturn(3600000L);
        when(jwtProperties.getRefreshTokenExpiryMs()).thenReturn(604800000L);
        when(jwtProperties.isCookieSecure()).thenReturn(false);
        when(jwtProperties.getCookieSameSite()).thenReturn("Lax");
        when(tokenEncryptionService.encrypt(anyString())).thenAnswer(invocation -> "enc_" + invocation.getArgument(0));
        when(tokenEncryptionService.decrypt(anyString())).thenAnswer(invocation -> {
            String val = invocation.getArgument(0);
            return val.startsWith("enc_") ? val.substring(4) : val;
        });
    }

    @Test
    @DisplayName("Security: Login response sets HttpOnly cookies for both access and refresh tokens")
    void testLogin_SetsHttpOnlyCookies() throws Exception {
        LoginRequest request = new LoginRequest("alice", "password123");
        AuthResponse authResponse = new AuthResponse(
            1L,
            "access_token_abc",
            "refresh_token_xyz",
            "Bearer",
            3600000L,
            "alice",
            "alice@example.com",
            List.of("ROLE_USER")
        );

        when(authService.login(any(LoginRequest.class))).thenReturn(authResponse);

        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(cookie().exists(CookieUtils.ACCESS_TOKEN_COOKIE_NAME))
            .andExpect(cookie().value(CookieUtils.ACCESS_TOKEN_COOKIE_NAME, "access_token_abc"))
            .andExpect(cookie().httpOnly(CookieUtils.ACCESS_TOKEN_COOKIE_NAME, true))
            .andExpect(cookie().path(CookieUtils.ACCESS_TOKEN_COOKIE_NAME, "/"))
            .andExpect(cookie().exists(CookieUtils.REFRESH_TOKEN_COOKIE_NAME))
            .andExpect(cookie().value(CookieUtils.REFRESH_TOKEN_COOKIE_NAME, "refresh_token_xyz"))
            .andExpect(cookie().httpOnly(CookieUtils.REFRESH_TOKEN_COOKIE_NAME, true))
            .andExpect(cookie().path(CookieUtils.REFRESH_TOKEN_COOKIE_NAME, "/"))
            .andExpect(jsonPath("$.code").value("AUTH_LOGIN_SUCCESS"))
            .andExpect(jsonPath("$.data.username").value("alice"));
    }

    @Test
    @DisplayName("Security: Refresh endpoint works seamlessly via HttpOnly cookie without request body")
    void testRefresh_ViaHttpOnlyCookie() throws Exception {
        AuthResponse refreshedResponse = new AuthResponse(
            1L,
            "new_access_token",
            "new_refresh_token",
            "Bearer",
            3600000L,
            "alice",
            "alice@example.com",
            List.of("ROLE_USER")
        );

        when(authService.refresh("cookie_refresh_token")).thenReturn(refreshedResponse);

        mockMvc.perform(post("/api/v1/auth/refresh")
                .cookie(new Cookie(CookieUtils.REFRESH_TOKEN_COOKIE_NAME, "cookie_refresh_token")))
            .andExpect(status().isOk())
            .andExpect(cookie().exists(CookieUtils.ACCESS_TOKEN_COOKIE_NAME))
            .andExpect(cookie().value(CookieUtils.ACCESS_TOKEN_COOKIE_NAME, "new_access_token"))
            .andExpect(cookie().httpOnly(CookieUtils.ACCESS_TOKEN_COOKIE_NAME, true))
            .andExpect(cookie().exists(CookieUtils.REFRESH_TOKEN_COOKIE_NAME))
            .andExpect(cookie().value(CookieUtils.REFRESH_TOKEN_COOKIE_NAME, "new_refresh_token"))
            .andExpect(cookie().httpOnly(CookieUtils.REFRESH_TOKEN_COOKIE_NAME, true))
            .andExpect(jsonPath("$.code").value("AUTH_REFRESH_SUCCESS"))
            .andExpect(jsonPath("$.data.username").value("alice"))
            .andExpect(jsonPath("$.data.accessToken").doesNotExist());
    }

    @Test
    @DisplayName("Security: Logout clears HttpOnly cookies with Max-Age=0")
    void testLogout_ClearsCookies() throws Exception {
        when(authService.logout(eq("cookie_refresh_token"), any())).thenReturn(new LogoutResponse("Logged out", "alice"));

        mockMvc.perform(post("/api/v1/auth/logout")
                .cookie(new Cookie(CookieUtils.REFRESH_TOKEN_COOKIE_NAME, "cookie_refresh_token")))
            .andExpect(status().isOk())
            .andExpect(cookie().exists(CookieUtils.ACCESS_TOKEN_COOKIE_NAME))
            .andExpect(cookie().maxAge(CookieUtils.ACCESS_TOKEN_COOKIE_NAME, 0))
            .andExpect(cookie().httpOnly(CookieUtils.ACCESS_TOKEN_COOKIE_NAME, true))
            .andExpect(cookie().exists(CookieUtils.REFRESH_TOKEN_COOKIE_NAME))
            .andExpect(cookie().maxAge(CookieUtils.REFRESH_TOKEN_COOKIE_NAME, 0))
            .andExpect(cookie().httpOnly(CookieUtils.REFRESH_TOKEN_COOKIE_NAME, true));
    }
}
