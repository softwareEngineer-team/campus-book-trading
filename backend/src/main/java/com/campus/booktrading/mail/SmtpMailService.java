package com.campus.booktrading.mail;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class SmtpMailService {
    public enum Outcome {
        ACCEPTED,
        FAILED,
        UNKNOWN
    }

    private final ObjectProvider<JavaMailSender> senders;
    private final String from;

    public SmtpMailService(ObjectProvider<JavaMailSender> senders, @Value("${app.mail.from:}") String from) {
        this.senders = senders;
        this.from = from;
    }

    public Outcome send(String recipient, String subject, String text) {
        JavaMailSender sender = senders.getIfAvailable();
        if (sender == null || from.isBlank()) {
            return Outcome.FAILED;
        }

        try {
            sender.send(message -> {
                MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
                helper.setFrom(from);
                helper.setTo(recipient);
                helper.setSubject(subject);
                helper.setText(text);
            });
            return Outcome.ACCEPTED;
        } catch (MailAuthenticationException | MailPreparationException ex) {
            return Outcome.FAILED;
        } catch (MailException ex) {
            // A transport interruption may hide the server's acceptance reply.
            return Outcome.UNKNOWN;
        }
    }
}
