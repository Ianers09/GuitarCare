package com.guitarcare.backend.mail;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** External system (SMTP) behaviour: emails are built correctly and mail-server failures never propagate. */
class MailServiceTests {

    @SuppressWarnings("unchecked")
    private static MailService service(JavaMailSender sender, String host) {
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(sender);
        return new MailService(provider, host, "guitarcare.app@gmail.com", "", "http://localhost:5173");
    }

    private static JavaMailSender senderWithRealMessages() {
        JavaMailSender sender = mock(JavaMailSender.class);
        when(sender.createMimeMessage()).thenAnswer(i -> new MimeMessage(Session.getInstance(new Properties())));
        return sender;
    }

    @Test
    void welcomeEmailIsAddressedToTheNewUser() throws Exception {
        JavaMailSender sender = senderWithRealMessages();
        service(sender, "smtp.gmail.com").sendWelcome("new.player@example.com", "Ada Lovelace");

        ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
        verify(sender).send(sent.capture());
        assertThat(sent.getValue().getAllRecipients()[0].toString()).isEqualTo("new.player@example.com");
        assertThat(sent.getValue().getSubject()).isEqualTo("Welcome to GuitarCare");
        assertThat(sent.getValue().getFrom()[0].toString()).contains("guitarcare.app@gmail.com");
    }

    @Test
    void smtpFailureIsLoggedAndNeverThrown() {
        JavaMailSender sender = senderWithRealMessages();
        doThrow(new MailSendException("Connection timed out")).when(sender).send(any(MimeMessage.class));
        MailService mail = service(sender, "smtp.gmail.com");

        assertThatCode(() -> mail.sendWelcome("x@example.com", "X")).doesNotThrowAnyException();
        assertThatCode(() -> mail.sendPasswordReset("x@example.com", "http://localhost:5173/reset-password?token=t")).doesNotThrowAnyException();
    }

    @Test
    void withoutSmtpNothingIsSent() {
        JavaMailSender sender = senderWithRealMessages();
        MailService mail = service(sender, "");
        assertThat(mail.isConfigured()).isFalse();
        mail.sendWelcome("x@example.com", "X");
        verify(sender, never()).send(any(MimeMessage.class));
    }
}
