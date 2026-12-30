package com.homerun.infra.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class VerificationMailSender {

    private final JavaMailSender mailSender;
    private final String from;

    public VerificationMailSender(JavaMailSender mailSender, @Value("${mail.from}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    /** 보내지 못하면 MailException을 던진다. */
    public void send(String email, String code, long validMinutes) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject("[그날의 홈런] 이메일 인증번호 안내");
        message.setText("인증번호는 %s입니다.\n%d분 안에 입력해 주세요.".formatted(code, validMinutes));
        mailSender.send(message);
    }
}
