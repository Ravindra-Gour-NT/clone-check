package com.nucleusteq.isms.service;

import com.nucleusteq.isms.enums.Status;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.PasswordResetToken;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.dto.ResetPasswordRequest;
import com.nucleusteq.isms.repository.PasswordResetTokenRepository;
import com.nucleusteq.isms.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    private static final String VALID_PASSWORD = "Valid-Password-123";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordResetTokenRepository tokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private EmailService emailService;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "frontendUrl", "https://isms.example");
        ReflectionTestUtils.setField(service, "expiryMinutes", 15);
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void createAndSendResetToken_sendsWelcomeEmailAfterCommit() {
        User user = User.builder()
                .userId(42L)
                .firstName("Org")
                .email("admin@example.com")
                .build();

        service.createAndSendResetToken(user, true);

        ArgumentCaptor<PasswordResetToken> tokenCaptor =
                ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        PasswordResetToken savedToken = tokenCaptor.getValue();
        assertEquals(user, savedToken.getUser());
        assertTrue(savedToken.getTokenHash().matches("[0-9a-f]{64}"));
        assertTrue(savedToken.getExpiresAt().isAfter(java.time.Instant.now()));
        verifyNoInteractions(emailService);

        TransactionSynchronizationManager.getSynchronizations()
                .forEach(synchronization -> synchronization.afterCommit());

        ArgumentCaptor<String> resetUrlCaptor =
                ArgumentCaptor.forClass(String.class);
        verify(emailService).sendWelcomeSetPasswordEmail(
                eq("admin@example.com"), eq("Org"), resetUrlCaptor.capture());

        String resetUrl = resetUrlCaptor.getValue();
        assertTrue(resetUrl.startsWith("https://isms.example/update-password?token="));
        String rawToken = resetUrl.substring(resetUrl.indexOf("token=") + 6);
        assertTrue(rawToken.startsWith("v1.INITIAL_SETUP."));
        assertNotEquals(savedToken.getTokenHash(), rawToken);
    }

    @Test
    void createAndSendUserOnboardingTokenUsesDedicatedWelcomeToken() {
        User user = User.builder()
                .userId(43L)
                .firstName("Evidence")
                .email("collector@example.com")
                .build();

        service.createAndSendUserOnboardingToken(user);

        ArgumentCaptor<PasswordResetToken> tokenCaptor =
                ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        verifyNoInteractions(emailService);

        TransactionSynchronizationManager.getSynchronizations()
                .forEach(synchronization -> synchronization.afterCommit());

        ArgumentCaptor<String> resetUrlCaptor =
                ArgumentCaptor.forClass(String.class);
        verify(emailService).sendWelcomeSetPasswordEmail(
                eq("collector@example.com"), eq("Evidence"), resetUrlCaptor.capture());
        String resetUrl = resetUrlCaptor.getValue();
        assertTrue(resetUrl.contains("token=v1.USER_ONBOARDING."));
        String rawToken = resetUrl.substring(resetUrl.indexOf("token=") + 6);
        assertNotEquals(tokenCaptor.getValue().getTokenHash(), rawToken);
    }

    @Test
    void processResetPassword_initialSetupActivatesUserForActiveOrganization() {
        String rawToken = "v1.INITIAL_SETUP.setup-secret";
        Organization organization = Organization.builder()
                .status(Status.ACTIVE)
                .build();
        User user = User.builder()
                .userId(42L)
                .email("admin@example.com")
                .isActive(false)
                .organization(organization)
                .build();
        PasswordResetToken token = token(user, rawToken);
        when(tokenRepository.findByTokenHash(sha256(rawToken)))
                .thenReturn(Optional.of(token));
        when(passwordEncoder.encode(VALID_PASSWORD))
                .thenReturn("encoded-new-password");

        service.processResetPassword(resetRequest(rawToken, VALID_PASSWORD));

        assertEquals("encoded-new-password", user.getPassword());
        assertTrue(user.getIsActive());
        assertEquals(Status.ACTIVE, organization.getStatus());
        assertTrue(token.isUsed());
        verify(userRepository).save(user);
        verify(tokenRepository).save(token);
    }

    @Test
    void processResetPassword_initialSetupRejectsInactiveOrganization() {
        String rawToken = "v1.INITIAL_SETUP.setup-secret";
        Organization organization = Organization.builder()
                .status(Status.INACTIVE)
                .build();
        User user = User.builder()
                .userId(42L)
                .email("admin@example.com")
                .isActive(false)
                .organization(organization)
                .build();
        PasswordResetToken token = token(user, rawToken);
        when(tokenRepository.findByTokenHash(sha256(rawToken)))
                .thenReturn(Optional.of(token));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.processResetPassword(resetRequest(rawToken, VALID_PASSWORD))
        );

        assertTrue(exception.getMessage().contains("Organization must be active"));
        assertFalse(user.getIsActive());
        assertEquals(Status.INACTIVE, organization.getStatus());
        assertFalse(token.isUsed());
        verify(passwordEncoder, never()).encode(anyString());
        verify(userRepository, never()).save(any(User.class));
        verify(tokenRepository, never()).save(any(PasswordResetToken.class));
    }

    @Test
    void processResetPassword_userOnboardingActivatesOnlyUser() {
        String rawToken = "v1.USER_ONBOARDING.setup-secret";
        Organization organization = Organization.builder()
                .status(Status.INACTIVE)
                .build();
        User user = User.builder()
                .userId(42L)
                .email("collector@example.com")
                .isActive(false)
                .organization(organization)
                .build();
        PasswordResetToken token = token(user, rawToken);
        when(tokenRepository.findByTokenHash(sha256(rawToken)))
                .thenReturn(Optional.of(token));
        when(passwordEncoder.encode(VALID_PASSWORD))
                .thenReturn("encoded-new-password");

        service.processResetPassword(resetRequest(rawToken, VALID_PASSWORD));

        assertTrue(user.getIsActive());
        assertEquals(Status.INACTIVE, organization.getStatus());
        assertTrue(token.isUsed());
        verify(userRepository).save(user);
        verify(tokenRepository).save(token);
    }

    @Test
    void processResetPassword_adminEmailChangeActivatesOnlyUser() {
        String rawToken = "v1.ADMIN_EMAIL_CHANGE.change-secret";
        Organization organization = Organization.builder()
                .status(Status.ACTIVE)
                .build();
        User user = User.builder()
                .userId(42L)
                .email("new-admin@example.com")
                .isActive(false)
                .organization(organization)
                .build();
        PasswordResetToken token = token(user, rawToken);
        when(tokenRepository.findByTokenHash(sha256(rawToken)))
                .thenReturn(Optional.of(token));
        when(passwordEncoder.encode(VALID_PASSWORD))
                .thenReturn("encoded-new-password");

        service.processResetPassword(resetRequest(rawToken, VALID_PASSWORD));

        assertTrue(user.getIsActive());
        assertEquals(Status.ACTIVE, organization.getStatus());
        assertTrue(token.isUsed());
    }

    @Test
    void processResetPassword_regularResetDoesNotActivateInactiveUserOrOrganization() {
        String rawToken = "v1.PASSWORD_RESET.reset-secret";
        Organization organization = Organization.builder()
                .status(Status.INACTIVE)
                .build();
        User user = User.builder()
                .userId(42L)
                .email("admin@example.com")
                .isActive(false)
                .organization(organization)
                .build();
        PasswordResetToken token = token(user, rawToken);
        when(tokenRepository.findByTokenHash(sha256(rawToken)))
                .thenReturn(Optional.of(token));
        when(passwordEncoder.encode(VALID_PASSWORD))
                .thenReturn("encoded-new-password");

        service.processResetPassword(resetRequest(rawToken, VALID_PASSWORD));

        assertFalse(user.getIsActive());
        assertEquals(Status.INACTIVE, organization.getStatus());
        assertTrue(token.isUsed());
    }

    private PasswordResetToken token(User user, String rawToken) {
        return PasswordResetToken.builder()
                .user(user)
                .tokenHash(sha256(rawToken))
                .expiresAt(Instant.now().plus(15, ChronoUnit.MINUTES))
                .build();
    }

    @Test
    void processResetPassword_rejectsWeakPasswordBeforeLoadingToken() {
        ResetPasswordRequest request = resetRequest("v1.PASSWORD_RESET.token", "weak");

        assertThrows(IllegalArgumentException.class,
                () -> service.processResetPassword(request));

        verifyNoInteractions(tokenRepository, passwordEncoder, userRepository);
    }

    private ResetPasswordRequest resetRequest(String token, String password) {
        ResetPasswordRequest request = new ResetPasswordRequest();
        request.setToken(token);
        request.setNewPassword(password);
        request.setConfirmPassword(password);
        return request;
    }

    private String sha256(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
