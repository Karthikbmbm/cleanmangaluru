package com.cleanmangaluru.service;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.security.Keys;

import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private static final String SECRET_KEY =
            "CleanMangaluruJwtSecretKeyForDevelopmentOnly123456789";

    private final JwtService jwtService = new JwtService(SECRET_KEY);

    private final SecretKey key = Keys.hmacShaKeyFor(
            SECRET_KEY.getBytes(StandardCharsets.UTF_8)
    );

    /*
     * TEST 1:
     * Verify that an expired JWT is rejected by JwtService.
     */
    @Test
    void expiredTokenMustBeRejected() {

        Date now = new Date();

        // Create a token that expired one minute ago.
        String expiredToken = Jwts.builder()
                .subject("cleaningtest@example.com")
                .claim("userId", 16L)
                .claim("role", "CUSTOMER")
                .issuedAt(new Date(now.getTime() - 120_000))
                .expiration(new Date(now.getTime() - 60_000))
                .signWith(key)
                .compact();

        // The service must throw ExpiredJwtException.
        assertThrows(
                ExpiredJwtException.class,
                () -> jwtService.extractEmail(expiredToken)
        );
    }

    /*
     * TEST 2:
     * Generate an expired JWT for local Postman testing.
     *
     * The token is printed to the Eclipse Console.
     */
    @Test
    void generateExpiredTokenForApiTesting() {

        Date now = new Date();

        String expiredToken = Jwts.builder()
                .subject("cleaningtest@example.com")
                .claim("userId", 16L)
                .claim("role", "CUSTOMER")
                .issuedAt(new Date(now.getTime() - 120_000))
                .expiration(new Date(now.getTime() - 60_000))
                .signWith(key)
                .compact();


    }
}