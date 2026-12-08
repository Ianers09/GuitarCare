package com.guitarcare.backend.mail;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;
import java.time.Year;

import static org.springframework.web.util.HtmlUtils.htmlEscape;

/**
 * Sends account emails over SMTP (MAIL_* settings; connect/read/write timeouts in application.properties).
 * If SMTP is not configured or the mail server fails, the failure is logged and the caller is never blocked or failed.
 */
@Service
public class MailService {
    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String host;
    private final String from;
    private final String publicUrl;

    public MailService(ObjectProvider<JavaMailSender> mailSender,
                       @Value("${spring.mail.host:}") String host,
                       @Value("${spring.mail.username:}") String username,
                       @Value("${app.mail.from:}") String from,
                       @Value("${app.public-url:http://localhost:5173}") String publicUrl) {
        this.mailSender = mailSender;
        this.host = host == null ? "" : host.trim();
        String configuredFrom = from == null ? "" : from.trim();
        this.from = !configuredFrom.isEmpty() ? configuredFrom
                : (username == null || username.isBlank() ? "no-reply@guitarcare.local" : username.trim());
        this.publicUrl = publicUrl.replaceAll("/+$", "");
    }

    public boolean isConfigured() {
        return !host.isEmpty() && mailSender.getIfAvailable() != null;
    }

    /** 6-digit code that confirms the email address and enables a new account. Runs in the background. */
    @Async
    public void sendVerificationCode(String email, String fullName, String code) {
        String text = "Hi " + firstName(fullName) + ",\n\n"
                + "Your GuitarCare verification code is: " + code + "\n\n"
                + "Enter it on the verification screen to activate your account. It expires in 15 minutes.\n\n"
                + "If you didn't sign up for GuitarCare, you can ignore this email.\n\n"
                + "GuitarCare";
        String body = paragraph("Hi " + htmlEscape(firstName(fullName)) + ",")
                + paragraph("Enter this code on the verification screen to activate your GuitarCare account:")
                + "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" style=\"margin:4px 0 22px;\"><tr>"
                + "<td style=\"background:#f6f2ec;border:1px solid #e7e1d7;border-radius:8px;padding:14px 22px;"
                + "font-family:'Courier New',Courier,monospace;font-size:30px;font-weight:bold;letter-spacing:8px;color:#1b1714;\">"
                + htmlEscape(code) + "</td></tr></table>"
                + paragraph("The code expires in <strong>15 minutes</strong>.")
                + muted("If you didn't sign up for GuitarCare, you can ignore this email. No account will be activated.");
        send(email, code + " is your GuitarCare verification code", text, layout("Confirm your email address", body), "verification code");
    }

    /** Sent once the email address is confirmed. Runs in the background so it never slows the user down. */
    @Async
    public void sendWelcome(String email, String fullName) {
        String first = firstName(fullName);
        String loginUrl = publicUrl + "/login";
        String text = "Hi " + first + ",\n\n"
                + "Your GuitarCare account is ready. You signed up with " + email + ".\n\n"
                + "Sign in: " + loginUrl + "\n\n"
                + "In GuitarCare you can:\n"
                + "  - add each of your guitars, with a photo\n"
                + "  - log setups, string changes, cleaning and repairs\n"
                + "  - schedule upcoming maintenance and add it to Google Calendar\n\n"
                + "If you didn't create this account, ignore this email or reply to let us know.\n\n"
                + "GuitarCare";
        String body = paragraph("Hi " + htmlEscape(first) + ",")
                + paragraph("Your GuitarCare account is ready. You signed up with <strong>" + htmlEscape(email) + "</strong>.")
                + button(loginUrl, "Sign in to GuitarCare")
                + paragraph("Here's what you can do next:")
                + "<ul style=\"margin:0 0 16px;padding-left:20px;color:#3d3833;\">"
                + "<li style=\"margin-bottom:6px;\">Add each of your guitars, with a photo</li>"
                + "<li style=\"margin-bottom:6px;\">Log setups, string changes, cleaning and repairs</li>"
                + "<li>Schedule upcoming maintenance and add it to Google Calendar</li></ul>"
                + muted("If you didn't create this account, you can ignore this email.");
        send(email, "Welcome to GuitarCare", text, layout("Your GuitarCare account is ready", body), "welcome");
    }

    /** Password-reset link. Falls back to printing the link in the backend log when SMTP is unavailable. */
    public void sendPasswordReset(String email, String resetUrl) {
        String text = "We received a request to reset the password for your GuitarCare account (" + email + ").\n\n"
                + "Reset your password: " + resetUrl + "\n\n"
                + "This link expires in 30 minutes and can only be used once.\n"
                + "If you didn't request a reset, you can ignore this email; your password won't change.\n\n"
                + "GuitarCare";
        String body = paragraph("We received a request to reset the password for your GuitarCare account "
                + "(<strong>" + htmlEscape(email) + "</strong>).")
                + button(resetUrl, "Reset password")
                + paragraph("This link expires in <strong>30 minutes</strong> and can only be used once.")
                + muted("If the button doesn't work, copy this link into your browser:<br>"
                        + "<a href=\"" + htmlEscape(resetUrl) + "\" style=\"color:#a8622a;word-break:break-all;\">" + htmlEscape(resetUrl) + "</a>")
                + muted("If you didn't request a reset, you can ignore this email. Your password won't change.");
        boolean sent = send(email, "Reset your GuitarCare password", text, layout("Reset your password", body), "password reset");
        if (!sent) {
            log.info("\n============================================================\n"
                    + "GUITARCARE PASSWORD RESET (email not sent)\nAccount: {}\nReset link (valid for 30 minutes, one use):\n{}\n"
                    + "============================================================", email, resetUrl);
        }
    }

    private boolean send(String to, String subject, String text, String html, String kind) {
        JavaMailSender sender = host.isEmpty() ? null : mailSender.getIfAvailable();
        if (sender == null) {
            log.warn("SMTP is not configured (MAIL_HOST is empty); {} email to {} was not sent.", kind, to);
            return false;
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(from, "GuitarCare");
            helper.setReplyTo(from);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(text, html);
            sender.send(message);
            log.info("Sent {} email to {}", kind, to);
            return true;
        } catch (MailException | MessagingException | UnsupportedEncodingException ex) {
            log.error("Sending {} email to {} failed: {}", kind, to, ex.getMessage());
            return false;
        }
    }

    // ───────────── Email layout (table-based, inline styles: renders the same in Gmail and Outlook) ─────────────

    private String layout(String heading, String body) {
        return "<!doctype html><html><body style=\"margin:0;padding:0;background:#f4f1ec;\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"background:#f4f1ec;padding:32px 12px;\">"
                + "<tr><td align=\"center\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"max-width:560px;"
                + "font-family:Arial,Helvetica,sans-serif;font-size:15px;line-height:1.6;color:#1b1714;\">"
                // header
                + "<tr><td style=\"background:#1d1916;padding:20px 28px;border-radius:8px 8px 0 0;\">"
                + "<span style=\"display:inline-block;width:28px;height:28px;line-height:28px;text-align:center;border-radius:6px;"
                + "background:#d58c43;color:#1d1916;font-weight:bold;font-size:13px;vertical-align:middle;\">GC</span>"
                + "<span style=\"color:#ffffff;font-size:18px;font-weight:bold;vertical-align:middle;margin-left:10px;\">GuitarCare</span>"
                + "</td></tr>"
                // card
                + "<tr><td style=\"background:#ffffff;padding:32px 28px 28px;border:1px solid #e7e1d7;border-top:0;border-radius:0 0 8px 8px;\">"
                + "<h1 style=\"margin:0 0 18px;font-size:21px;line-height:1.3;color:#1b1714;\">" + htmlEscape(heading) + "</h1>"
                + body
                + "</td></tr>"
                // footer
                + "<tr><td style=\"padding:18px 8px;text-align:center;font-size:12px;color:#8a8078;\">"
                + "GuitarCare · Guitar maintenance and service tracking<br>"
                + "You're receiving this because of activity on your GuitarCare account.<br>"
                + "© " + Year.now().getValue() + " GuitarCare</td></tr>"
                + "</table></td></tr></table></body></html>";
    }

    private static String paragraph(String html) {
        return "<p style=\"margin:0 0 16px;color:#3d3833;\">" + html + "</p>";
    }

    private static String muted(String html) {
        return "<p style=\"margin:0 0 12px;font-size:13px;color:#8a8078;\">" + html + "</p>";
    }

    private static String button(String url, String label) {
        return "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" style=\"margin:8px 0 24px;\"><tr>"
                + "<td style=\"border-radius:6px;background:#d58c43;\">"
                + "<a href=\"" + htmlEscape(url) + "\" style=\"display:inline-block;padding:12px 22px;font-size:15px;font-weight:bold;"
                + "color:#1d1916;text-decoration:none;border-radius:6px;\">" + htmlEscape(label) + "</a>"
                + "</td></tr></table>";
    }

    private static String firstName(String fullName) {
        if (fullName == null || fullName.isBlank()) return "there";
        return fullName.trim().split("\\s+")[0];
    }
}
