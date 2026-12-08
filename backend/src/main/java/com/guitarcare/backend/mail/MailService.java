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
import org.springframework.web.util.HtmlUtils;

/**
 * Sends account emails over SMTP (MAIL_* settings). Connect/read/write timeouts are set in application.properties.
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
        this.from = !configuredFrom.isEmpty() ? configuredFrom : (username == null || username.isBlank() ? "no-reply@guitarcare.local" : username.trim());
        this.publicUrl = publicUrl.replaceAll("/+$", "");
    }

    public boolean isConfigured() {
        return !host.isEmpty() && mailSender.getIfAvailable() != null;
    }

    /** Welcome email after registration. Runs in the background so sign-up is never slowed down by SMTP. */
    @Async
    public void sendWelcome(String email, String fullName) {
        String first = fullName == null || fullName.isBlank() ? "there" : fullName.trim().split("\\s+")[0];
        String text = "Hi " + first + ",\n\n"
                + "Your GuitarCare account has been created with this email address.\n\n"
                + "You can sign in here: " + publicUrl + "/login\n\n"
                + "With GuitarCare you can keep each guitar's service history, schedule upcoming maintenance "
                + "and add it to Google Calendar.\n\n"
                + "If you didn't create this account, you can ignore this email.\n\n"
                + "— GuitarCare";
        String html = "<div style=\"font-family:Arial,Helvetica,sans-serif;font-size:15px;line-height:1.55;color:#1b1714;max-width:520px\">"
                + "<p>Hi " + HtmlUtils.htmlEscape(first) + ",</p>"
                + "<p>Your <strong>GuitarCare</strong> account has been created with this email address.</p>"
                + "<p><a href=\"" + publicUrl + "/login\" style=\"display:inline-block;background:#1d1916;color:#fff;"
                + "padding:10px 18px;border-radius:6px;text-decoration:none\">Sign in to GuitarCare</a></p>"
                + "<p>You can keep each guitar's service history, schedule upcoming maintenance and add it to Google Calendar.</p>"
                + "<p style=\"color:#7b7168;font-size:13px\">If you didn't create this account, you can ignore this email.</p>"
                + "</div>";
        send(email, "Welcome to GuitarCare", text, html, "welcome");
    }

    /** Password-reset link. Falls back to printing the link in the backend log when SMTP is unavailable. */
    public void sendPasswordReset(String email, String resetUrl) {
        String text = "We received a request to reset your GuitarCare password.\n\n"
                + "Open this link within 30 minutes (it can be used once):\n" + resetUrl
                + "\n\nIf you did not request this, you can ignore this email.";
        String html = "<div style=\"font-family:Arial,Helvetica,sans-serif;font-size:15px;line-height:1.55;color:#1b1714;max-width:520px\">"
                + "<p>We received a request to reset your <strong>GuitarCare</strong> password.</p>"
                + "<p><a href=\"" + HtmlUtils.htmlEscape(resetUrl) + "\" style=\"display:inline-block;background:#1d1916;color:#fff;"
                + "padding:10px 18px;border-radius:6px;text-decoration:none\">Reset password</a></p>"
                + "<p style=\"color:#7b7168;font-size:13px\">The link expires in 30 minutes and can be used once. "
                + "If you didn't request this, you can ignore this email.</p></div>";
        if (!send(email, "Reset your GuitarCare password", text, html, "password reset")) {
            log.info("\n============================================================\n"
                    + "GUITARCARE PASSWORD RESET (SMTP unavailable)\nAccount: {}\nReset link (valid for 30 minutes, one use):\n{}\n"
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
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(text, html);
            sender.send(message);
            log.info("Sent {} email to {}", kind, to);
            return true;
        } catch (MailException | MessagingException | java.io.UnsupportedEncodingException ex) {
            log.error("Sending {} email to {} failed: {}", kind, to, ex.getMessage());
            return false;
        }
    }
}
