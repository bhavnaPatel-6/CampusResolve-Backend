package com.campusResolve.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class SmtpPasswordSetupEmailSender implements PasswordSetupEmailSender {

    private final JavaMailSender mailSender;
    private final String from;

    public SmtpPasswordSetupEmailSender(JavaMailSender mailSender,
                                        @Value("${app.mail.from:}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public void sendCode(String email, String code) {
        if (from.isBlank()) {
            throw new IllegalStateException("MAIL_FROM must be configured before sending setup codes");
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject("CampusResolve password setup code");
        message.setText("Your CampusResolve verification code is " + code
                + ". It expires in 10 minutes. If you did not request this, ignore this email.");
        mailSender.send(message);
    }
}
