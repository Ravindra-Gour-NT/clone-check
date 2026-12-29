package com.nucleusteq.isms.utils;

import java.util.List;

/**
 * Centralized HTML email templates for ISMS.
 */
public final class EmailTemplates {

    private EmailTemplates() { }

    private static final String PRIMARY_COLOR  = "#e74860";
    private static final String APP_NAME       = "ISMS";
    private static final String COMPANY_NAME   = "Nucleustq Team";

    public static final String RESET_SUBJECT = APP_NAME + " - Reset Your Password";

    public static String resetPasswordHtml(String firstName, String resetUrl, int expiryMinutes) {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <body style="margin:0;padding:0;font-family:Arial,sans-serif;background:#f4f4f4;">
                  <table width="100%%" cellpadding="0" cellspacing="0" style="background:#f4f4f4;padding:40px 0;">
                    <tr><td align="center">
                      <table width="600" cellpadding="0" cellspacing="0"
                             style="background:#ffffff;border-radius:8px;overflow:hidden;box-shadow:0 2px 8px rgba(0,0,0,.08);">

                        <!-- Header -->
                        <tr>
                          <td style="background:%s;padding:24px 32px;">
                            <h1 style="margin:0;color:#ffffff;font-size:20px;">%s</h1>
                          </td>
                        </tr>

                        <!-- Body -->
                        <tr>
                          <td style="padding:32px;">
                            <p style="margin:0 0 16px;color:#333;font-size:15px;">Hi <strong>%s</strong>,</p>
                            <p style="margin:0 0 16px;color:#555;font-size:14px;line-height:1.6;">
                              We received a request to reset your password. Click the button below to create a new one.
                            </p>
                            <p style="margin:0 0 8px;color:#888;font-size:13px;">
                              This link expires in <strong>%d minutes</strong>.
                            </p>
                            <p style="text-align:center;margin:28px 0;">
                              <a href="%s"
                                 style="background:%s;color:#ffffff;padding:12px 28px;text-decoration:none;
                                        border-radius:6px;font-size:15px;font-weight:bold;display:inline-block;">
                                Reset Password
                              </a>
                            </p>
                            <p style="color:#888;font-size:13px;line-height:1.5;">
                              If you did not request a password reset, you can safely ignore this email.
                              Your password will not change.
                            </p>
                          </td>
                        </tr>

                        <!-- Footer -->
                        <tr>
                          <td style="background:#f9f9f9;padding:16px 32px;border-top:1px solid #eee;">
                            <p style="margin:0;color:#aaa;font-size:12px;">
                              %s &mdash; %s. This is an automated email, please do not reply.
                            </p>
                          </td>
                        </tr>

                      </table>
                    </td></tr>
                  </table>
                </body>
                </html>
                """.formatted(
                        PRIMARY_COLOR, APP_NAME,
                        firstName, expiryMinutes,
                        resetUrl, PRIMARY_COLOR,
                        APP_NAME, COMPANY_NAME
                );
    }


    public static final String WELCOME_SUBJECT = "Welcome to " + APP_NAME + " - Set Your Password";

    public static String welcomeSetPasswordHtml(String firstName, String resetUrl, int expiryMinutes) {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <body style="margin:0;padding:0;font-family:Arial,sans-serif;background:#f4f4f4;">
                  <table width="100%%" cellpadding="0" cellspacing="0" style="background:#f4f4f4;padding:40px 0;">
                    <tr><td align="center">
                      <table width="600" cellpadding="0" cellspacing="0"
                             style="background:#ffffff;border-radius:8px;overflow:hidden;box-shadow:0 2px 8px rgba(0,0,0,.08);">

                        <!-- Header -->
                        <tr>
                          <td style="background:%s;padding:24px 32px;">
                            <h1 style="margin:0;color:#ffffff;font-size:20px;">Welcome to %s!</h1>
                          </td>
                        </tr>

                        <!-- Body -->
                        <tr>
                          <td style="padding:32px;">
                            <p style="margin:0 0 16px;color:#333;font-size:15px;">Hi <strong>%s</strong>,</p>
                            <p style="margin:0 0 16px;color:#555;font-size:14px;line-height:1.6;">
                              Your %s account has been created. To get started, please set your password
                              by clicking the button below.
                            </p>
                            <p style="margin:0 0 8px;color:#888;font-size:13px;">
                              This link expires in <strong>%d minutes</strong>.
                            </p>
                            <p style="text-align:center;margin:28px 0;">
                              <a href="%s"
                                 style="background:%s;color:#ffffff;padding:12px 28px;text-decoration:none;
                                        border-radius:6px;font-size:15px;font-weight:bold;display:inline-block;">
                                Set My Password
                              </a>
                            </p>
                            <p style="color:#888;font-size:13px;line-height:1.5;">
                              If you did not expect this email, please contact your administrator.
                            </p>
                          </td>
                        </tr>

                        <!-- Footer -->
                        <tr>
                          <td style="background:#f9f9f9;padding:16px 32px;border-top:1px solid #eee;">
                            <p style="margin:0;color:#aaa;font-size:12px;">
                              %s &mdash; %s. This is an automated email, please do not reply.
                            </p>
                          </td>
                        </tr>

                      </table>
                    </td></tr>
                  </table>
                </body>
                </html>
                """.formatted(
                        PRIMARY_COLOR, APP_NAME,
                        firstName, APP_NAME, expiryMinutes,
                        resetUrl, PRIMARY_COLOR,
                        APP_NAME, COMPANY_NAME
                );
    }

    public static final String EVIDENCE_SUBMITTED_SUBJECT =
            APP_NAME + " - Evidence Submitted for Department Review";

    public static String evidenceSubmittedHtml(
            String departmentHeadFirstName,
            String projectName,
            String departmentName,
            List<String> submittedControls,
            String reviewUrl
    ) {
        String controlsList = submittedControls.stream()
                .map(EmailTemplates::escapeHtml)
                .map(control -> "<li style=\"margin:0 0 8px;\">" + control + "</li>")
                .collect(java.util.stream.Collectors.joining());
        return """
                <!DOCTYPE html>
                <html lang="en">
                <body style="margin:0;padding:0;font-family:Arial,sans-serif;background:#f4f4f4;">
                  <table width="600" cellpadding="0" cellspacing="0"
                         style="background:#ffffff;border-radius:8px;overflow:hidden;">
                    <tr>
                      <td style="background:%s;padding:24px 32px;">
                        <h1 style="margin:0;color:#ffffff;font-size:20px;">%s Evidence Submitted</h1>
                      </td>
                    </tr>
                    <tr>
                      <td style="padding:32px;color:#444;font-size:14px;line-height:1.6;">
                        <p>Hi <strong>%s</strong>,</p>
                        <p>Evidence collection is complete for the assigned controls in
                           <strong>%s</strong>. The following controls are ready for your department review.</p>
                        <p><strong>Project:</strong> %s</p>
                        <ul style="padding-left:22px;">%s</ul>
                        <p>Please review the controls in the ISMS portal.</p>
                        <p style="text-align:center;margin:28px 0;">
                          <a href="%s"
                             style="background:%s;color:#ffffff;padding:12px 28px;text-decoration:none;
                                    border-radius:6px;font-size:15px;font-weight:bold;display:inline-block;">
                            Open Review Queue
                          </a>
                        </p>
                      </td>
                    </tr>
                    <tr>
                      <td style="background:#f9f9f9;padding:16px 32px;border-top:1px solid #eee;">
                        <p style="margin:0;color:#aaa;font-size:12px;">
                          %s &mdash; %s. This is an automated email, please do not reply.
                        </p>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(
                PRIMARY_COLOR, APP_NAME,
                escapeHtml(departmentHeadFirstName),
                escapeHtml(departmentName),
                escapeHtml(projectName),
                controlsList,
                escapeHtml(reviewUrl),
                PRIMARY_COLOR, APP_NAME, COMPANY_NAME
        );
    }

    public static final String EVIDENCE_REJECTED_SUBJECT =
            APP_NAME + " - Evidence Rejected - Action Required";

    public static String evidenceRejectedHtml(
            String collectorFirstName,
            String projectName,
            String departmentName,
            String controlCode,
            String controlName,
            String reviewerName,
            String reason,
            String tasksUrl
    ) {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <body style="margin:0;padding:0;font-family:Arial,sans-serif;background:#f4f4f4;">
                  <table width="600" cellpadding="0" cellspacing="0"
                         style="background:#ffffff;border-radius:8px;overflow:hidden;">
                    <tr>
                      <td style="background:%s;padding:24px 32px;">
                        <h1 style="margin:0;color:#ffffff;font-size:20px;">%s Evidence Rejected</h1>
                      </td>
                    </tr>
                    <tr>
                      <td style="padding:32px;color:#444;font-size:14px;line-height:1.6;">
                        <p>Hi <strong>%s</strong>,</p>
                        <p>Your evidence was rejected by <strong>%s</strong> and needs rework.</p>
                        <p><strong>Project:</strong> %s<br>
                           <strong>Department:</strong> %s<br>
                           <strong>Control:</strong> %s &mdash; %s</p>
                        <p><strong>Rejection reason:</strong></p>
                        <blockquote style="margin:8px 0;padding:12px 16px;background:#f9f9f9;border-left:4px solid %s;">
                          %s
                        </blockquote>
                        <p>Open My Tasks to review the reason and resubmit the evidence.</p>
                        <p style="text-align:center;margin:28px 0;">
                          <a href="%s"
                             style="background:%s;color:#ffffff;padding:12px 28px;text-decoration:none;
                                    border-radius:6px;font-size:15px;font-weight:bold;display:inline-block;">
                            Open My Tasks
                          </a>
                        </p>
                      </td>
                    </tr>
                    <tr>
                      <td style="background:#f9f9f9;padding:16px 32px;border-top:1px solid #eee;">
                        <p style="margin:0;color:#aaa;font-size:12px;">
                          %s &mdash; %s. This is an automated email, please do not reply.
                        </p>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(
                PRIMARY_COLOR, APP_NAME,
                escapeHtml(collectorFirstName),
                escapeHtml(reviewerName),
                escapeHtml(projectName),
                escapeHtml(departmentName),
                escapeHtml(controlCode),
                escapeHtml(controlName),
                PRIMARY_COLOR,
                escapeHtml(reason),
                escapeHtml(tasksUrl),
                PRIMARY_COLOR,
                APP_NAME, COMPANY_NAME
        );
    }

    public static final String EVIDENCE_ACCEPTED_SUBJECT =
            APP_NAME + " - Evidence Accepted by Department Review";

    public static String evidenceAcceptedHtml(
            String collectorFirstName,
            String projectName,
            String departmentName,
            String controlCode,
            String controlName,
            String reviewerName,
            boolean orgReviewReleased,
            String tasksUrl
    ) {
        String reviewStatus = orgReviewReleased
                ? "All departments have completed internal review, so the control is now available for Org Review."
                : "This control is accepted by Department Review and is waiting for all other departments with assigned controls to finish their internal review before Org Review begins.";
        return """
                <!DOCTYPE html>
                <html lang="en">
                <body style="margin:0;padding:0;font-family:Arial,sans-serif;background:#f4f4f4;">
                  <table width="600" cellpadding="0" cellspacing="0"
                         style="background:#ffffff;border-radius:8px;overflow:hidden;">
                    <tr>
                      <td style="background:%s;padding:24px 32px;">
                        <h1 style="margin:0;color:#ffffff;font-size:20px;">%s Evidence Accepted</h1>
                      </td>
                    </tr>
                    <tr>
                      <td style="padding:32px;color:#444;font-size:14px;line-height:1.6;">
                        <p>Hi <strong>%s</strong>,</p>
                        <p>Your evidence was accepted by Department Review, completed by <strong>%s</strong>,
                           and is being processed for the next stage.</p>
                        <p><strong>Project:</strong> %s<br>
                           <strong>Department:</strong> %s<br>
                           <strong>Control:</strong> %s &mdash; %s</p>
                        <p>%s</p>
                        <p style="text-align:center;margin:28px 0;">
                          <a href="%s"
                             style="background:%s;color:#ffffff;padding:12px 28px;text-decoration:none;
                                    border-radius:6px;font-size:15px;font-weight:bold;display:inline-block;">
                            Open My Tasks
                          </a>
                        </p>
                      </td>
                    </tr>
                    <tr>
                      <td style="background:#f9f9f9;padding:16px 32px;border-top:1px solid #eee;">
                        <p style="margin:0;color:#aaa;font-size:12px;">
                          %s &mdash; %s. This is an automated email, please do not reply.
                        </p>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(
                PRIMARY_COLOR, APP_NAME,
                escapeHtml(collectorFirstName),
                escapeHtml(reviewerName),
                escapeHtml(projectName),
                escapeHtml(departmentName),
                escapeHtml(controlCode),
                escapeHtml(controlName),
                reviewStatus,
                escapeHtml(tasksUrl),
                PRIMARY_COLOR,
                APP_NAME, COMPANY_NAME
        );
    }

    public static final String DEPARTMENT_REVIEW_COMPLETE_SUBJECT =
            APP_NAME + " - Department Internal Reviews Complete";

    public static String departmentReviewCompleteHtml(
            String firstName,
            String projectName,
            int departmentCount,
            int controlCount,
            String reviewUrl
    ) {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <body style="margin:0;padding:0;font-family:Arial,sans-serif;background:#f4f4f4;">
                  <table width="600" cellpadding="0" cellspacing="0"
                         style="background:#ffffff;border-radius:8px;overflow:hidden;">
                    <tr>
                      <td style="background:%s;padding:24px 32px;">
                        <h1 style="margin:0;color:#ffffff;font-size:20px;">%s Department Reviews Complete</h1>
                      </td>
                    </tr>
                    <tr>
                      <td style="padding:32px;color:#444;font-size:14px;line-height:1.6;">
                        <p>Hi <strong>%s</strong>,</p>
                        <p>All department internal reviews for <strong>%s</strong> are complete.
                           All %d active controls assigned for auditing across %d department(s) have been accepted.</p>
                        <p>Org Review can now begin. Please onboard or assign an Org Internal Auditor if needed.</p>
                        <p style="text-align:center;margin:28px 0;">
                          <a href="%s"
                             style="background:%s;color:#ffffff;padding:12px 28px;text-decoration:none;
                                    border-radius:6px;font-size:15px;font-weight:bold;display:inline-block;">
                            Open Review Queue
                          </a>
                        </p>
                      </td>
                    </tr>
                    <tr>
                      <td style="background:#f9f9f9;padding:16px 32px;border-top:1px solid #eee;">
                        <p style="margin:0;color:#aaa;font-size:12px;">
                          %s &mdash; %s. This is an automated email, please do not reply.
                        </p>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(
                PRIMARY_COLOR, APP_NAME,
                escapeHtml(firstName),
                escapeHtml(projectName),
                controlCount,
                departmentCount,
                escapeHtml(reviewUrl),
                PRIMARY_COLOR,
                APP_NAME, COMPANY_NAME
        );
    }

    public static String controlWorkflowUpdateHtml(
            String recipientFirstName,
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
            String actionUrl
    ) {
        String commentBlock = (comment != null && !comment.isBlank())
                ? """
                  <div style="margin:16px 0;padding:12px 16px;background:#fff8f8;border-left:4px solid %s;border-radius:4px;">
                    <div style="font-size:12px;font-weight:bold;color:#666;margin-bottom:4px;">Comment / Reason</div>
                    <div style="color:#333;font-size:14px;">%s</div>
                  </div>
                  """.formatted(PRIMARY_COLOR, escapeHtml(comment.trim()))
                : "";
        return """
                <!DOCTYPE html>
                <html lang="en">
                <body style="margin:0;padding:0;font-family:Arial,sans-serif;background:#f4f4f4;">
                  <table width="100%%" cellpadding="0" cellspacing="0" style="background:#f4f4f4;padding:32px 0;">
                    <tr><td align="center">
                      <table width="600" cellpadding="0" cellspacing="0"
                             style="background:#ffffff;border-radius:8px;overflow:hidden;box-shadow:0 2px 8px rgba(0,0,0,.08);">
                        <tr>
                          <td style="background:%s;padding:24px 32px;">
                            <h1 style="margin:0;color:#ffffff;font-size:20px;">%s &mdash; %s</h1>
                          </td>
                        </tr>
                        <tr>
                          <td style="padding:32px;color:#444;font-size:14px;line-height:1.6;">
                            <p style="margin:0 0 12px;">Hi <strong>%s</strong>,</p>
                            <p style="margin:0 0 16px;">%s</p>
                            <table width="100%%" cellpadding="8" cellspacing="0"
                                   style="background:#f9fafb;border:1px solid #ececec;border-radius:6px;font-size:13px;margin-bottom:16px;">
                              <tr><td style="color:#666;width:130px;"><strong>Control</strong></td><td>%s &mdash; %s</td></tr>
                              <tr><td style="color:#666;"><strong>Project</strong></td><td>%s</td></tr>
                              <tr><td style="color:#666;"><strong>Department</strong></td><td>%s</td></tr>
                              <tr><td style="color:#666;"><strong>Status</strong></td><td><strong>%s</strong></td></tr>
                              <tr><td style="color:#666;"><strong>Updated By</strong></td><td>%s</td></tr>
                            </table>
                            %s
                            <p style="text-align:center;margin:24px 0 8px;">
                              <a href="%s"
                                 style="background:%s;color:#ffffff;padding:12px 28px;text-decoration:none;
                                        border-radius:6px;font-size:15px;font-weight:bold;display:inline-block;">
                                %s
                              </a>
                            </p>
                          </td>
                        </tr>
                        <tr>
                          <td style="background:#f9f9f9;padding:16px 32px;border-top:1px solid #eee;">
                            <p style="margin:0;color:#aaa;font-size:12px;">
                              %s &mdash; %s. This is an automated email, please do not reply.
                            </p>
                          </td>
                        </tr>
                      </table>
                    </td></tr>
                  </table>
                </body>
                </html>
                """.formatted(
                PRIMARY_COLOR,
                APP_NAME,
                escapeHtml(heading),
                escapeHtml(recipientFirstName == null || recipientFirstName.isBlank() ? "there" : recipientFirstName),
                escapeHtml(summaryText),
                escapeHtml(controlCode),
                escapeHtml(controlName),
                escapeHtml(projectName),
                escapeHtml(departmentName == null || departmentName.isBlank() ? "—" : departmentName),
                escapeHtml(statusLabel),
                escapeHtml(actorName == null || actorName.isBlank() ? "System" : actorName),
                commentBlock,
                escapeHtml(actionUrl),
                PRIMARY_COLOR,
                escapeHtml(actionLabel),
                APP_NAME,
                COMPANY_NAME
        );
    }

    private static String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
