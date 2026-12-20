
package com.cleanmangaluru.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String SECRET_KEY =
            "CleanMangaluruJwtSecretKeyForDevelopmentOnly123456789";

    private static final String EMAIL =
            "cleaningtest@example.com";

    private final JwtService jwtService =
            new JwtService(SECRET_KEY);

    private final SecretKey key =
            Keys.hmacShaKeyFor(
                    SECRET_KEY.getBytes(StandardCharsets.UTF_8)
            );

    private String createToken(
            SecretKey signingKey,
            Date issuedAt,
            Date expiration) {

        return Jwts.builder()
                .subject(EMAIL)
                .claim("userId", 100L)
                .claim("role", "CUSTOMER")
                .issuedAt(issuedAt)
                .expiration(expiration)
                .signWith(signingKey)
                .compact();
    }

    // TEST 1: Valid token

    @Test
    void validTokenMustReturnCorrectEmailAndRole() {

        Date now = new Date();

        String token = createToken(
                key,
                new Date(now.getTime() - 1000),
                new Date(now.getTime() + 60000)
        );

        assertEquals(EMAIL, jwtService.extractEmail(token));
        assertEquals("CUSTOMER", jwtService.extractRole(token));
    }

    // TEST 2: Expired token

    @Test
    void expiredTokenMustBeRejected() {

        Date now = new Date();

        String expiredToken = createToken(
                key,
                new Date(now.getTime() - 120000),
                new Date(now.getTime() - 60000)
        );

        assertThrows(
                ExpiredJwtException.class,
                () -> jwtService.extractEmail(expiredToken)
        );
    }

    // TEST 3: Tampered signature

    @Test
    void tamperedSignatureMustBeRejected() {

        Date now = new Date();

        String token = createToken(
                key,
                now,
                new Date(now.getTime() + 60000)
        );

        String[] parts = token.split("\\.");

        assertEquals(3, parts.length);

        char replacement =
                parts[2].charAt(0) == 'A' ? 'B' : 'A';

        parts[2] =
                replacement + parts[2].substring(1);

        String tamperedToken = String.join(".", parts);

        assertThrows(
                JwtException.class,
                () -> jwtService.extractEmail(tamperedToken)
        );
    }

    // TEST 4: Different signing key

    @Test
    void tokenSignedWithDifferentSecretMustBeRejected() {

        String differentSecret =
                "AnotherDifferentJwtSecretKeyForTesting123456789";

        SecretKey differentKey =
                Keys.hmacShaKeyFor(
                        differentSecret.getBytes(StandardCharsets.UTF_8)
                );

        Date now = new Date();

        String token = createToken(
                differentKey,
                now,
                new Date(now.getTime() + 60000)
        );

        assertThrows(
                JwtException.class,
                () -> jwtService.extractEmail(token)
        );
    }

    // TEST 5: Short secret

    @Test
    void shortSecretMustBeRejected() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new JwtService("short-secret")
        );
    }

    // TEST 6: Null secret

    @Test
    void nullSecretMustBeRejected() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new JwtService(null)
        );
    }

    // TEST 7: Generated token claims and expiration

    @Test
    void generatedTokenMustContainExpectedClaimsAndExpiration() {

        ReflectionTestUtils.setField(
                jwtService,
                "expirationTime",
                60000L
        );

        Date beforeGeneration = new Date();

        String token = jwtService.generateToken(
                100L,
                EMAIL,
                "CUSTOMER"
        );

        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        assertEquals(EMAIL, claims.getSubject());
        assertEquals("CUSTOMER", claims.get("role"));

        Number userId = (Number) claims.get("userId");

        assertNotNull(userId);
        assertEquals(100L, userId.longValue());

        assertNotNull(claims.getIssuedAt());
        assertNotNull(claims.getExpiration());

        assertTrue(
                claims.getExpiration().after(beforeGeneration),
                "Generated JWT must have a future expiration"
        );
    }
}
