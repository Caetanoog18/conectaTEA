package com.github.caetanoog18.conectatea.identity.invitation;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Service
public class InvitationMailService {
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
                    .withZone(ZoneId.of("America/Sao_Paulo"));

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String baseUrl;
    private final String sender;

    public InvitationMailService(
            ObjectProvider<JavaMailSender> mailSender,
            @Value("${app.invitation.base-url:http://localhost:8088}")
            String baseUrl,
            @Value("${app.invitation.sender:no-reply@conectatea.local}")
            String sender
    ) {
        this.mailSender = mailSender;
        this.baseUrl = validateBaseUrl(baseUrl);
        this.sender = sender;
    }

    public void send(Invitation invitation, String token) {
        JavaMailSender client = mailSender.getIfAvailable();

        if (client == null) {
            throw unavailable();
        }

        String link = baseUrl + "/register#" + token;

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(sender);
        message.setTo(invitation.email());
        message.setSubject("ConectaTEA — Convite para cadastro");

        message.setText("""
                Olá!

                Você recebeu um convite para acessar o ConectaTEA.

                Para concluir seu cadastro, acesse o endereço:

                %s

                Este convite é válido até %s, horário de Brasília.

                O link é pessoal e poderá ser utilizado uma única vez.

                Caso não reconheça este convite, ignore esta mensagem.

                Equipe ConectaTEA
                """.formatted(
                link,
                DATE_FORMAT.format(invitation.expiresAt())
        ));

        try {
            client.send(message);
        } catch (MailException exception) {
            throw unavailable();
        }
    }

    private String validateBaseUrl(String value) {
        URI uri = URI.create(value);

        boolean secure = "https".equalsIgnoreCase(uri.getScheme());

        boolean local = "http".equalsIgnoreCase(uri.getScheme())
                && ("localhost".equals(uri.getHost())
                || "127.0.0.1".equals(uri.getHost()));

        if ((!secure && !local)
                || uri.getHost() == null
                || uri.getUserInfo() != null
                || uri.getQuery() != null
                || uri.getFragment() != null) {
            throw new IllegalArgumentException("Invalid invitation base URL");
        }

        return value.replaceAll("/+$", "");
    }

    private ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Invitation delivery unavailable");
    }
}