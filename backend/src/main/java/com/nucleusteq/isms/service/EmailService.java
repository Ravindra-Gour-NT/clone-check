package com.nucleusteq.isms.service;

import com.nucleusteq.isms.utils.EmailTemplates;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;

/**
 * Sends HTML emails via Spring Mail.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${app.email.from}")
    private String fromAddress;

    @Value("${app.password-reset.expiry-minutes:15}")
    private int expiryMinutes;
    /**
     * Sends a password-reset link email.
     */
    @Async
    public void sendPasswordResetEmail(String toEmail, String firstName, String resetUrl) {
        sendEmail(
                toEmail,
                EmailTemplates.RESET_SUBJECT,
                EmailTemplates.resetPasswordHtml(firstName, resetUrl, expiryMinutes)
        );
        log.info("Password reset email dispatched to: {}", toEmail);
    }

    /**
     * Sends a welcome + set-password email to a newly created user.
     */
    @Async
    public void sendWelcomeSetPasswordEmail(String toEmail, String firstName, String resetUrl) {
        sendEmail(
                toEmail,
                EmailTemplates.WELCOME_SUBJECT,
                EmailTemplates.welcomeSetPasswordHtml(firstName, resetUrl, expiryMinutes)
        );
        log.info("Welcome/set-password email dispatched to: {}", toEmail);
    }

    private void sendEmail(String toEmail, String subject, String htmlBody) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);   
            mailSender.send(message);
        } catch (Exception e) {
            log.error("Failed to send email to {}: {}", toEmail, e.getMessage());
        }
    }
}
