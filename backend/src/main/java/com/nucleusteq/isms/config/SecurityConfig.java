package com.nucleusteq.isms.config;

import com.nucleusteq.isms.utils.JwtAccessDeniedHandler;
import com.nucleusteq.isms.utils.JwtAuthenticationEntryPoint;
import com.nucleusteq.isms.utils.JwtAuthenticationFilter;

import lombok.RequiredArgsConstructor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;

import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;

import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;

import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.security.web.SecurityFilterChain;

import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.Collections;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;

    private final JwtAccessDeniedHandler jwtAccessDeniedHandler;

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public PasswordEncoder passwordEncoder() {

        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) {

        try {
            return config.getAuthenticationManager();
        } catch (Exception e) {
            throw new RuntimeException("Failed to get AuthenticationManager", e);
        }
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

        http
                .csrf(AbstractHttpConfigurer::disable)

                .cors(cors -> cors.configurationSource(corsConfigurationSource()))

                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )

                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                        .accessDeniedHandler(jwtAccessDeniedHandler)
                )

                .authorizeHttpRequests(auth -> auth
                        // Public endpoints
                        .requestMatchers("/auth/**").permitAll()
                        .requestMatchers("/api/health").permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()

                        // Protected endpoints - Portal Admin only
                        .requestMatchers("/api/policies/create").hasRole("PORTAL_ADMIN")
                        .requestMatchers("/api/controls/create").hasRole("PORTAL_ADMIN")
                        .requestMatchers("/api/template/**").hasRole("PORTAL_ADMIN")
                        .requestMatchers("/api/organizations/create").hasRole("PORTAL_ADMIN")

                        // Organization Admin endpoints
                        .requestMatchers("/api/organizations/*/departments/**").hasAnyRole("PORTAL_ADMIN", "ORGANIZATION_ADMIN")
                        .requestMatchers("/api/organizations/*/users/**").hasAnyRole("PORTAL_ADMIN", "ORGANIZATION_ADMIN")
                        .requestMatchers("/api/projects/*/scope-controls").hasAnyRole("PORTAL_ADMIN", "ORGANIZATION_ADMIN")

                        // Department Head endpoints
                        .requestMatchers("/api/departments/*/overview").hasAnyRole("DEPARTMENT_HEAD", "ORGANIZATION_ADMIN", "PORTAL_ADMIN")
                        .requestMatchers("/api/departments/*/controls").hasAnyRole("DEPARTMENT_HEAD", "ORGANIZATION_ADMIN", "PORTAL_ADMIN")

                        // Evidence Collector endpoints
                        .requestMatchers("/api/evidence/upload").hasAnyRole("EVIDENCE_COLLECTOR", "DEPARTMENT_HEAD", "ORGANIZATION_ADMIN", "PORTAL_ADMIN")
                        .requestMatchers("/api/evidence/*/download").hasAnyRole("EVIDENCE_COLLECTOR", "DEPARTMENT_INTERNAL_AUDITOR", "ORGANIZATION_INTERNAL_AUDITOR", "EXTERNAL_AUDITOR", "ORGANIZATION_ADMIN", "PORTAL_ADMIN")

                        // Auditor endpoints
                        .requestMatchers("/api/audit/**").hasAnyRole("DEPARTMENT_INTERNAL_AUDITOR", "ORGANIZATION_INTERNAL_AUDITOR", "EXTERNAL_AUDITOR", "ORGANIZATION_ADMIN", "PORTAL_ADMIN")
                        .requestMatchers("/api/evidence/approve").hasAnyRole("DEPARTMENT_INTERNAL_AUDITOR", "ORGANIZATION_INTERNAL_AUDITOR", "EXTERNAL_AUDITOR", "ORGANIZATION_ADMIN", "PORTAL_ADMIN")

                        // All other authenticated endpoints
                        .anyRequest().authenticated()
                )

                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(Arrays.asList(
                "http://localhost:3000",
                "http://localhost:3001",
                "http://localhost:5173"
        ));

        configuration.setAllowedMethods(Arrays.asList(
                "GET",
                "POST",
                "PUT",
                "DELETE",
                "PATCH",
                "OPTIONS"
        ));

        configuration.setAllowedHeaders(Collections.singletonList("*"));

        configuration.setAllowCredentials(true);

        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", configuration);

        return source;
    }
}