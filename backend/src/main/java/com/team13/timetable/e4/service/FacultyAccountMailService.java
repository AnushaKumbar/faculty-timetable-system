package com.team13.timetable.e4.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Sends account messages through university SMTP, or writes them to an ignored local development outbox. */
@Service
public class FacultyAccountMailService {
    private final ObjectProvider<JavaMailSender> mailSender;
    private final boolean smtpEnabled;
    private final String from;
    private final Path outbox;

    public FacultyAccountMailService(ObjectProvider<JavaMailSender> mailSender,
                                     @Value("${faculty-auth.mail.smtp-enabled:false}") boolean smtpEnabled,
                                     @Value("${faculty-auth.mail.from:noreply@kletech.ac.in}") String from,
                                     @Value("${faculty-auth.mail.dev-outbox:target/faculty-auth-outbox}") String outbox) {
        this.mailSender = mailSender;
        this.smtpEnabled = smtpEnabled;
        this.from = from;
        this.outbox = Path.of(outbox);
    }

    public void send(String recipient, String subject, String body) {
        if (smtpEnabled) {
            JavaMailSender sender = mailSender.getIfAvailable();
            if (sender == null) throw new IllegalStateException("SMTP is enabled but mail is not configured.");
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(recipient);
            message.setSubject(subject);
            message.setText(body);
            sender.send(message);
            return;
        }
        try {
            Files.createDirectories(outbox);
            Files.writeString(outbox.resolve("mail-" + System.currentTimeMillis() + ".txt"),
                    "To: " + recipient + "\nSubject: " + subject + "\n\n" + body + "\n",
                    StandardOpenOption.CREATE_NEW);
        } catch (IOException exception) {
            throw new IllegalStateException("Development mail outbox could not be written.", exception);
        }
    }
}
