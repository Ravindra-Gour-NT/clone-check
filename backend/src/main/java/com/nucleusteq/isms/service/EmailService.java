package com.nucleusteq.isms.service;

import com.nucleusteq.isms.utils.EmailTemplates;
import jakarta.mail.MessagingException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;
import java.util.List;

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

    @Value("${app.frontend.url}")
    private String frontendUrl;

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

    @Async
    public void sendEvidenceSubmittedEmail(
            String toEmail,
            String departmentHeadFirstName,
            String projectName,
            String departmentName,
            List<String> submittedControls
    ) {
        String baseUrl = frontendUrl.endsWith("/")
                ? frontendUrl.substring(0, frontendUrl.length() - 1)
                : frontendUrl;
        String reviewUrl = baseUrl + "/isms/review-queue";
        sendEmail(
                toEmail,
                EmailTemplates.EVIDENCE_SUBMITTED_SUBJECT,
                EmailTemplates.evidenceSubmittedHtml(
                        departmentHeadFirstName,
                        projectName,
                        departmentName,
                        submittedControls,
                        reviewUrl
                )
        );
        log.info("Evidence submission notification dispatched to {}", toEmail);
    }

    @Async
    public void sendEvidenceRejectedEmail(
            String toEmail,
            String collectorFirstName,
            String projectName,
            String departmentName,
            String controlCode,
            String controlName,
            String reviewerName,
            String reason
    ) {
        String baseUrl = frontendUrl.endsWith("/")
                ? frontendUrl.substring(0, frontendUrl.length() - 1)
                : frontendUrl;
        String tasksUrl = baseUrl + "/isms/my-tasks";
        sendEmail(
                toEmail,
                EmailTemplates.EVIDENCE_REJECTED_SUBJECT,
                EmailTemplates.evidenceRejectedHtml(
                        collectorFirstName,
                        projectName,
                        departmentName,
                        controlCode,
                        controlName,
                        reviewerName,
                        reason,
                        tasksUrl
                )
        );
        log.info("Evidence rejection notification dispatched to {}", toEmail);
    }

    @Async
    public void sendEvidenceAcceptedEmail(
            String toEmail,
            String collectorFirstName,
            String projectName,
            String departmentName,
            String controlCode,
            String controlName,
            String reviewerName,
            boolean orgReviewReleased
    ) {
        String baseUrl = frontendUrl.endsWith("/")
                ? frontendUrl.substring(0, frontendUrl.length() - 1)
                : frontendUrl;
        String tasksUrl = baseUrl + "/isms/my-tasks";
        sendEmail(
                toEmail,
                EmailTemplates.EVIDENCE_ACCEPTED_SUBJECT,
                EmailTemplates.evidenceAcceptedHtml(
                        collectorFirstName,
                        projectName,
                        departmentName,
                        controlCode,
                        controlName,
                        reviewerName,
                        orgReviewReleased,
                        tasksUrl
                )
        );
        log.info("Evidence acceptance notification dispatched to {}", toEmail);
    }

    @Async
    public void sendDepartmentReviewCompleteEmail(
            String toEmail,
            String firstName,
            String projectName,
            int departmentCount,
            int controlCount
    ) {
        String baseUrl = frontendUrl.endsWith("/")
                ? frontendUrl.substring(0, frontendUrl.length() - 1)
                : frontendUrl;
        String reviewUrl = baseUrl + "/isms/review-queue";
        sendEmail(
                toEmail,
                EmailTemplates.DEPARTMENT_REVIEW_COMPLETE_SUBJECT,
                EmailTemplates.departmentReviewCompleteHtml(
                        firstName, projectName, departmentCount, controlCount, reviewUrl)
        );
        log.info("Department review completion notification dispatched to {}", toEmail);
    }

    @Async
    public void sendControlWorkflowNotificationEmail(
            String toEmail,
            String recipientFirstName,
            String subject,
            String heading,
            String summaryText,
            String projectName,
            String departmentName,
            String controlCode,
            String controlName,
            String statusLabel,
            String actorName,
            String comment,
            String actionLabel,
            String actionPath
    ) {
        String baseUrl = frontendUrl.endsWith("/")
                ? frontendUrl.substring(0, frontendUrl.length() - 1)
                : frontendUrl;
        String safePath = (actionPath != null && actionPath.startsWith("/"))
                ? actionPath
                : "/isms/review-queue";
        sendEmail(
                toEmail,
                subject,
                EmailTemplates.controlWorkflowUpdateHtml(
                        recipientFirstName,
                        heading,
                        summaryText,
                        projectName,
                        departmentName,
                        controlCode,
                        controlName,
                        statusLabel,
                        actorName,
                        comment,
                        actionLabel,
                        baseUrl + safePath
                )
        );
        log.info("Workflow notification '{}' dispatched to {}", subject, toEmail);
    }

    private void sendEmail(String toEmail, String subject, String htmlBody) {
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);
        } catch (MessagingException e) {
            log.error("Failed to prepare email for {}", toEmail, e);
            throw new IllegalStateException("Failed to prepare email for " + toEmail, e);
        }

        try {
            mailSender.send(message);
        } catch (MailException e) {
            log.error("Failed to send email to {}", toEmail, e);
            throw e;
        }
    }
}
