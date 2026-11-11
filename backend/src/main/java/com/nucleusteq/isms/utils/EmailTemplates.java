package com.nucleusteq.isms.utils;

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
}
