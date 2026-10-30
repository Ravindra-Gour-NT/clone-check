package com.nucleusteq.isms.utils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.nucleusteq.isms.enums.UserRoleType;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Component
@Slf4j
public class JwtTokenProvider {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.expiration}")
    private long jwtExpirationMs;

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(
            Long userId,
            String email,
            Long organizationId,
            List<String> roles,
            List<Long> departmentIds,
            String firstName,
            String lastName) {

        return Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("organization_id", organizationId)
                .claim("roles", roles)
                .claim("department_ids", departmentIds)
                .claim("firstName", firstName)
                .claim("lastName", lastName)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + jwtExpirationMs))
                .signWith(getSigningKey())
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

    public Long getOrganizationIdFromToken(String token) {
        return getClaims(token).get("organization_id", Long.class);
    }

    public List<String> getRolesFromToken(String token) {
        Object roles = getClaims(token).get("roles");
        if (!(roles instanceof List<?> roleClaims)) {
            return List.of();
        }

        List<String> parsedRoles = new ArrayList<>();
        for (Object role : roleClaims) {
            if (!(role instanceof String roleName)) {
                return List.of();
            }
            parsedRoles.add(roleName);
        }
        return List.copyOf(parsedRoles);
    }

    public List<Long> getDepartmentIdsFromToken(String token) {
        Object departmentIds = getClaims(token).get("department_ids");
        if (!(departmentIds instanceof List<?> departmentClaims)) {
            return List.of();
        }

        List<Long> parsedDepartmentIds = new ArrayList<>();
        for (Object departmentId : departmentClaims) {
            if (!(departmentId instanceof Number number)) {
                return List.of();
            }
            parsedDepartmentIds.add(number.longValue());
        }
        return List.copyOf(parsedDepartmentIds);
    }

}