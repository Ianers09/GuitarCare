package com.guitarcare.backend.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Delivers password-reset links by SMTP when MAIL_HOST is configured. If SMTP is not configured or the mail
 * server fails, the link is written to the backend log so local development still works and nothing crashes.
 */
@Component
public class PasswordResetNotifier {
    private static final Logger log = LoggerFactory.getLogger(PasswordResetNotifier.class);
    private final ObjectProvider<JavaMailSender> mailSender;
    private final String mailHost;
    private final String from;

    public PasswordResetNotifier(ObjectProvider<JavaMailSender> mailSender,
                                 @Value("${spring.mail.host:}") String mailHost,
                                 @Value("${app.mail.from:no-reply@guitarcare.local}") String from) {
        this.mailSender = mailSender;
        this.mailHost = mailHost == null ? "" : mailHost.trim();
        this.from = from;
    }

    public void send(String email, String resetUrl) {
        JavaMailSender sender = mailHost.isEmpty() ? null : mailSender.getIfAvailable();
        if (sender != null) {
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom(from);
                message.setTo(email);
                message.setSubject("Reset your GuitarCare password");
                message.setText("We received a request to reset your GuitarCare password.\n\n"
                        + "Open this link within 30 minutes (it can be used once):\n" + resetUrl
                        + "\n\nIf you did not request this, you can ignore this email.");
                sender.send(message);
                log.info("Password reset email sent.");
                return;
            } catch (MailException ex) {
                log.error("SMTP delivery of the password reset email failed; falling back to the backend log. Cause: {}", ex.getMessage());
            }
        }
        log.info("\n============================================================\n"
                + "GUITARCARE DEVELOPMENT PASSWORD RESET\nAccount: {}\nReset link (valid for 30 minutes, one use):\n{}\n"
                + "============================================================", email, resetUrl);
    }
}
