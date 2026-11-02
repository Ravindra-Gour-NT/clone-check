package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.ForgotPasswordRequest;
import com.nucleusteq.isms.dto.ResetPasswordRequest;
import com.nucleusteq.isms.model.PasswordResetToken;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.PasswordResetTokenRepository;
import com.nucleusteq.isms.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PasswordResetService {

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    @Value("${app.frontend.url}")
    private String frontendUrl;

    @Value("${app.password-reset.expiry-minutes:15}")
    private int expiryMinutes;

    /**
     * Generate token + send email.
     */

    @Transactional
    public void processForgotPassword(ForgotPasswordRequest request) {
        String cleanEmail = request.getEmail().trim().toLowerCase();

        Optional<User> userOptional = userRepository.findByEmail(cleanEmail);
        if (userOptional.isEmpty()) {
            log.info("Forgot password requested for non-existent email: {}", cleanEmail);
            return;
        }

        User user = userOptional.get();
        createAndSendResetToken(user, false);
    }

    /**
     * Shared method for both forgot-password and new-user-onboarding flows.
     */
    @Transactional
    public void createAndSendResetToken(User user, boolean isWelcome) {

        tokenRepository.invalidateAllByUserId(user.getUserId());

        String rawToken = UUID.randomUUID().toString();

        String tokenHash = sha256(rawToken);

        PasswordResetToken resetToken = PasswordResetToken.builder()
                .user(user)
                .tokenHash(tokenHash)
                .expiresAt(Instant.now().plus(expiryMinutes, ChronoUnit.MINUTES))
                .build();
        tokenRepository.save(resetToken);

        String resetUrl = frontendUrl + "/update-password?token=" + rawToken;


        if (isWelcome) {
            emailService.sendWelcomeSetPasswordEmail(user.getEmail(), user.getFirstName(), resetUrl);
        } else {
            emailService.sendPasswordResetEmail(user.getEmail(), user.getFirstName(), resetUrl);
        }

        log.info("Password reset token created for user: {} (welcome={})", user.getEmail(), isWelcome);
    }


    @Transactional
    public void processResetPassword(ResetPasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new IllegalArgumentException("Passwords do not match");
        }

        String tokenHash = sha256(request.getToken());

        PasswordResetToken resetToken = tokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired password reset link"));

        if (resetToken.isExpired()) {
            throw new IllegalArgumentException("Password reset link has expired. Please request a new one");
        }

        if (resetToken.isUsed()) {
            throw new IllegalArgumentException("This password reset link has already been used");
        }

        User user = resetToken.getUser();
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        resetToken.setUsedAt(Instant.now());
        tokenRepository.save(resetToken);

        log.info("Password successfully reset for user: {}", user.getEmail());
    }

    private String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new RuntimeException("Failed to hash token", e);
        }
    }
}

