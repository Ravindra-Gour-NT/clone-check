package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.ForgotPasswordRequest;
import com.nucleusteq.isms.dto.ResetPasswordRequest;
import com.nucleusteq.isms.dto.audit.AuditEvent;
import com.nucleusteq.isms.enums.Status;
import com.nucleusteq.isms.model.PasswordResetToken;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.PasswordResetTokenRepository;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.validation.PasswordPolicy;
import com.nucleusteq.isms.utils.AuditConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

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
    private final AuditService auditService;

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

    /** Creates the organization-admin initial setup token or a regular reset token. */
    @Transactional
    public void createAndSendResetToken(User user, boolean isWelcome) {
        createAndSendToken(
                user,
                isWelcome ? TokenPurpose.INITIAL_SETUP : TokenPurpose.PASSWORD_RESET
        );
    }

    @Transactional
    public void createAndSendUserOnboardingToken(User user) {
        createAndSendToken(user, TokenPurpose.USER_ONBOARDING);
    }

    @Transactional
    public void createAndSendAdminEmailChangeToken(User user) {
        createAndSendToken(user, TokenPurpose.ADMIN_EMAIL_CHANGE);
    }

    @Transactional
    public void invalidateOutstandingTokensForUser(Long userId) {
        tokenRepository.invalidateAllByUserId(userId);
    }

    private void createAndSendToken(User user, TokenPurpose purpose) {
        tokenRepository.invalidateAllByUserId(user.getUserId());

        String rawToken = purpose.prefix + UUID.randomUUID();
        String tokenHash = sha256(rawToken);

        PasswordResetToken resetToken = PasswordResetToken.builder()
                .user(user)
                .tokenHash(tokenHash)
                .expiresAt(Instant.now().plus(expiryMinutes, ChronoUnit.MINUTES))
                .build();
        tokenRepository.save(resetToken);
        String action = switch (purpose) {
            case INITIAL_SETUP, USER_ONBOARDING -> "PASSWORD_SETUP_LINK_SENT";
            case ADMIN_EMAIL_CHANGE -> "ADMIN_EMAIL_CHANGE_LINK_SENT";
            case PASSWORD_RESET -> "PASSWORD_RESET_LINK_SENT";
        };
        auditService.record(
                AuditConstants.ENTITY_USER,
                user.getUserId(),
                user.getOrganization() != null ? user.getOrganization().getId() : null,
                action,
                null,
                null,
                null
        );

        String resetUrl = frontendUrl + "/update-password?token=" + rawToken;

        Runnable emailDispatch;
        if (purpose != TokenPurpose.PASSWORD_RESET) {
            emailDispatch = () -> emailService.sendWelcomeSetPasswordEmail(
                    user.getEmail(), user.getFirstName(), resetUrl);
        } else {
            emailDispatch = () -> emailService.sendPasswordResetEmail(
                    user.getEmail(), user.getFirstName(), resetUrl);
        }

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            emailDispatch.run();
                        }
                    });
        } else {
            emailDispatch.run();
        }

        log.info("Password token created for user: {} (purpose={})",
                user.getEmail(), purpose);
    }


    @Transactional
    public void processResetPassword(ResetPasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new IllegalArgumentException("Passwords do not match");
        }
        if (!PasswordPolicy.isValid(request.getNewPassword())) {
            throw new IllegalArgumentException(PasswordPolicy.MESSAGE);
        }

        TokenPurpose purpose = TokenPurpose.fromToken(request.getToken());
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
        if (purpose == TokenPurpose.INITIAL_SETUP
                && (user.getOrganization() == null
                || user.getOrganization().getStatus() != Status.ACTIVE)) {
            throw new IllegalArgumentException(
                    "Organization must be active before the Org Admin can complete account setup"
            );
        }
        boolean wasActive = Boolean.TRUE.equals(user.getIsActive());
        String oldOrganizationStatus = user.getOrganization() != null
                ? user.getOrganization().getStatus().name()
                : null;
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        if (purpose == TokenPurpose.INITIAL_SETUP) {
            user.setIsActive(true);
        } else if (purpose == TokenPurpose.USER_ONBOARDING) {
            user.setIsActive(true);
        } else if (purpose == TokenPurpose.ADMIN_EMAIL_CHANGE) {
            user.setIsActive(true);
        }
        userRepository.save(user);

        resetToken.setUsedAt(Instant.now());
        tokenRepository.save(resetToken);
        auditService.record(new AuditEvent(
                AuditConstants.ENTITY_USER,
                user.getUserId(),
                user.getOrganization() != null ? user.getOrganization().getId() : null,
                AuditConstants.ACTION_PASSWORD_RESET,
                "Password reset completed",
                user.getUserId(),
                AuditService.values(
                        "active", wasActive,
                        "organizationStatus", oldOrganizationStatus
                ),
                AuditService.values(
                        "active", user.getIsActive(),
                        "organizationStatus", user.getOrganization() != null
                                ? user.getOrganization().getStatus().name()
                                : null
                )
        ));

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

    private enum TokenPurpose {
        INITIAL_SETUP("v1.INITIAL_SETUP."),
        USER_ONBOARDING("v1.USER_ONBOARDING."),
        ADMIN_EMAIL_CHANGE("v1.ADMIN_EMAIL_CHANGE."),
        PASSWORD_RESET("v1.PASSWORD_RESET.");

        private final String prefix;

        TokenPurpose(String prefix) {
            this.prefix = prefix;
        }

        private static TokenPurpose fromToken(String token) {
            for (TokenPurpose purpose : values()) {
                if (token.startsWith(purpose.prefix)) {
                    return purpose;
                }
            }
            if (token.startsWith("v1.")) {
                throw new IllegalArgumentException(
                        "Invalid or expired password reset link");
            }
            return PASSWORD_RESET;
        }
    }
}
