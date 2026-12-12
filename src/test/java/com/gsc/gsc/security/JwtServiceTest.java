package com.gsc.gsc.security;

import static org.junit.jupiter.api.Assertions.*;

import io.jsonwebtoken.ExpiredJwtException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

class JwtServiceTest {

    // Clave Base64 válida (>= 256 bits para HS256)
    private static final String SECRET_BASE64 =
            "dGhpc2lzYXZlcnlzZWNyZXRrZXlmb3Jqd3R0ZXN0aW5nMTIzNDU2";

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secretKey", SECRET_BASE64);
        ReflectionTestUtils.setField(jwtService, "jwtExpiration", 60_000L);
    }

    @Test
    void shouldGenerateTokenWithSubjectAndRoleClaim() {
        String token_admin = jwtService.generateToken("admintestaccount", "ADMIN");

        assertNotNull(token_admin);
        assertEquals("admintestaccount", jwtService.extractUsername(token_admin));
        assertEquals("ADMIN", jwtService.extractClaim(token_admin, claims -> claims.get("role", String.class)));

        String token_monitor = jwtService.generateToken("monitortestaccount", "MONITOR");

        assertNotNull(token_monitor);
        assertEquals("monitortestaccount", jwtService.extractUsername(token_monitor));
        assertEquals("MONITOR", jwtService.extractClaim(token_monitor, claims -> claims.get("role", String.class)));

        String token_sala = jwtService.generateToken("salatestaccount", "USER");

        assertNotNull(token_sala);
        assertEquals("salatestaccount", jwtService.extractUsername(token_sala));
        assertEquals("USER", jwtService.extractClaim(token_sala, claims -> claims.get("role", String.class)));
    }

    @Test
    void shouldReturnTrueWhenTokenMatchesUserAndIsNotExpired() {
        String token = jwtService.generateToken("usertestaccount", "USER");
        UserDetails user = User.withUsername("usertestaccount")
                .password("encoded")
                .roles("USER")
                .build();

        assertTrue(jwtService.isTokenValid(token, user));
    }

    @Test
    void shouldReturnFalseWhenUsernameDoesNotMatch() {
        String token = jwtService.generateToken("sala1", "USER");
        UserDetails otherUser = User.withUsername("sala2")
                .password("encoded")
                .roles("USER")
                .build();

        assertFalse(jwtService.isTokenValid(token, otherUser));
    }

    @Test
    void shouldReturnFalseWhenUsernameDoesNotMatchUserDetails() {
        String token = jwtService.generateToken("sala5", "USER");
        UserDetails differentUser = User.withUsername("sala1")
                .password("encoded")
                .roles("USER")
                .build();

        assertFalse(jwtService.isTokenValid(token, differentUser));
    }

    @Test
    void shouldThrowExpiredJwtExceptionWhenTokenIsExpired() {
        ReflectionTestUtils.setField(jwtService, "jwtExpiration", -1_000L);
        String expiredToken = jwtService.generateToken("sala4", "USER");
        UserDetails user = User.withUsername("sala4")
                .password("encoded")
                .roles("USER")
                .build();

        assertThrows(ExpiredJwtException.class, () -> jwtService.isTokenValid(expiredToken, user));
    }
}