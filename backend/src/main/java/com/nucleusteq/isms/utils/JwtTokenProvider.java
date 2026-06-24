package com.nucleusteq.isms.utils;

import com.nucleusteq.isms.enums.UserRole;
import com.nucleusteq.isms.model.UserRoleType;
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

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.expiration}")
    private long jwtExpirationMs;

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(Long userId, String email, UserRole role, String firstName, String lastName, UserRoleType roleType,
                                Long organizationId, Long departmentId) {

        return Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("role", role.name())
                .claim("roleType", roleType.name())
                .claim("organizationId", organizationId)
                .claim("departmentId", departmentId)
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

    /**     * Generate token with extended claims including roleType, organization, and department     */
    public String generateToken(
            Long userId,
            String email,
            UserRoleType roleType,
            Long organizationId,
            Long departmentId,
            String firstName,
            String lastName) {

        return Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("roleType", roleType != null ? roleType.name() : null)
                .claim("organizationId", organizationId)
                .claim("departmentId", departmentId)
                .claim("firstName", firstName)
                .claim("lastName", lastName)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + jwtExpirationMs))
                .signWith(getSigningKey())
                .compact();
    }

    /**     * Extract UserRoleType from token     */
    public UserRoleType getRoleTypeFromToken(String token) {
        String roleTypeStr = getClaims(token).get("roleType", String.class);
        if (roleTypeStr == null) {
            return null;
        }
        try {
            return UserRoleType.valueOf(roleTypeStr);
        } catch (IllegalArgumentException e) {
            log.error("Invalid role type in token: {}", roleTypeStr);
            return null;
        }
    }

    /**     * Extract organization ID from token     */
    public Long getOrganizationIdFromToken(String token) {
        return getClaims(token).get("organizationId", Long.class);
    }

    /**     * Extract department ID from token     */
    public Long getDepartmentIdFromToken(String token) {
        return getClaims(token).get("departmentId", Long.class);
    }
}