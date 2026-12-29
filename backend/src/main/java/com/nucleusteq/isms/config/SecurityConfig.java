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

                        .requestMatchers("/auth/**", "/api/v1/auth/**").permitAll()

                        .requestMatchers("/api/health").permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()

                        // Control evidence attachments are managed by organization and department roles.
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/controls/*/evidence/*/attach")
                                .hasAnyRole("ORG_ADMIN", "DEPT_HEAD")
                        .requestMatchers(org.springframework.http.HttpMethod.DELETE,
                                "/api/controls/*/evidence/*/attachment",
                                "/api/controls/*/evidence/*/files/*")
                                .hasAnyRole("ORG_ADMIN", "DEPT_HEAD")
                        .requestMatchers(org.springframework.http.HttpMethod.GET,
                                "/api/controls/*/evidence/*/file",
                                "/api/controls/*/evidence/*/files/*")
                                .hasAnyRole("ORG_ADMIN", "DEPT_HEAD")
                        .requestMatchers("/api/v1/project-control-evidence/**")
                                .hasAnyRole("ORG_ADMIN", "DEPT_HEAD")

                        // Catalog endpoints enforce role and record ownership in their services.
                        .requestMatchers("/api/controls/**", "/api/policies/**",
                                "/api/trust-services-criteria/**", "/api/control-families/**")
                                .hasAnyRole("PORTAL_ADMIN", "ORG_ADMIN", "DEPT_HEAD")
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/v1/templates/**")
                                .hasAnyRole("PORTAL_ADMIN", "ORG_ADMIN")
                        .requestMatchers("/api/v1/templates/**").hasRole("PORTAL_ADMIN")
                        .requestMatchers("/api/v1/controls-library/**")
                                .hasAnyRole("PORTAL_ADMIN", "ORG_ADMIN", "DEPT_HEAD")
                        .requestMatchers("/api/organizations/create").hasRole("PORTAL_ADMIN")

                        // MVP2 Project allocation — Portal Admin allots templates to orgs
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/v1/organizations/*/projects/allot")
                                .hasRole("PORTAL_ADMIN")
                        // MVP2 Custom projects — Org Admin or Portal Admin
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/v1/organizations/*/projects/custom")
                                .hasAnyRole("PORTAL_ADMIN", "ORG_ADMIN")
                        // MVP2 Archive — Portal Admin only
                        .requestMatchers(org.springframework.http.HttpMethod.DELETE, "/api/v1/organizations/*/projects/*")
                                .hasRole("PORTAL_ADMIN")
                        // MVP2 Project read/update — Org Admin and Portal Admin
                        .requestMatchers("/api/v1/organizations/*/projects/**").hasAnyRole("PORTAL_ADMIN", "ORG_ADMIN")

                        // MVP2 Scoping (Org Admin only) & FSM Workflow (BE-2)
                        .requestMatchers(org.springframework.http.HttpMethod.PATCH, "/api/v1/projects/*/controls/*/disable", "/api/v1/projects/*/controls/*/enable")
                                .hasRole("ORG_ADMIN")
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/v1/projects/*/controls/supplemental", "/api/v1/projects/*/controls/assign-departments")
                                .hasRole("ORG_ADMIN")
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/v1/projects/*/controls/*/org-review/**")
                                .hasAnyRole("ORG_INTERNAL_AUDITOR", "ORG_ADMIN", "PORTAL_ADMIN")
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/v1/projects/*/controls/*/external-review/**")
                                .hasAnyRole("EXTERNAL_AUDITOR", "PORTAL_ADMIN")
                        .requestMatchers("/api/v1/projects/*/controls/**").authenticated()
                        .requestMatchers("/api/v1/workflow/queue").authenticated()
                        .requestMatchers("/api/v1/tasks/my").hasRole("EVIDENCE_COLLECTOR")

                        // Organization, Department & User Management (v1)
                        .requestMatchers("/api/v1/departments/**").hasAnyRole("PORTAL_ADMIN", "ORG_ADMIN", "DEPT_HEAD")
                        .requestMatchers("/api/v1/organizations/*/users/**").hasAnyRole("PORTAL_ADMIN", "ORG_ADMIN", "DEPT_HEAD")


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
                "http://localhost:5176",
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