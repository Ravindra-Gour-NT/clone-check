package com.nucleusteq.isms.utils;

import com.nucleusteq.isms.enums.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.function.Function;

@Component
@Slf4j
public class JwtTokenProvider {

    @Value("${jwt.secret:your-secret-key-change-in-production-very-long-secret-key}")
    private String jwtSecret;

    @Value("${jwt.expiration:86400000}")
    private long jwtExpirationMs;

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(Long userId, String email, UserRole role, String firstName, String lastName) {

        return Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("role", role.name())
                .claim("firstName", firstName)
                .claim("lastName", lastName)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + jwtExpirationMs))
                .signWith(getSigningKey()) // ✅ correct new syntax
                .compact();
    }

    public boolean validateToken(String token) {
        try {

            Jwts.parser()
                    .verifyWith(getSigningKey())
                    .build()
                    .parseSignedClaims(token);

            return true;

        } catch (JwtException | IllegalArgumentException e) {

            log.error("JWT validation failed: {}", e.getMessage());

            return false;
        }
    }

    public String getEmailFromToken(String token) {

        return getClaims(token).getSubject();
    }

    public Long getUserIdFromToken(String token) {

        return getClaims(token).get("userId", Long.class);
    }

    public UserRole getRoleFromToken(String token) {

        String role = getClaims(token).get("role", String.class);

        return UserRole.valueOf(role);
    }

    public String getFirstNameFromToken(String token) {

        return getClaims(token).get("firstName", String.class);
    }

    public String getLastNameFromToken(String token) {

        return getClaims(token).get("lastName", String.class);
    }

    public long getExpirationTimeMs() {

        return jwtExpirationMs;
    }

    public String getTokenFromRequest(HttpServletRequest request) {

        String bearerToken = request.getHeader("Authorization");

        if (bearerToken != null && bearerToken.startsWith("Bearer ")) {

            return bearerToken.substring(7);
        }

        return null;
    }

    private Claims getClaims(String token) {

        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}