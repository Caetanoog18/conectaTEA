package com.github.caetanoog18.notification;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Service
@ConditionalOnProperty(
        name = "notification.enabled",
        havingValue = "true"
)
public class NotificationMailService {
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.of("America/Sao_Paulo"));

    private final JavaMailSender mail;
    private final String sender;
    private final String baseUrl;

    public NotificationMailService(
            JavaMailSender mail,
            @Value("${notification.sender}") String sender,
            @Value("${notification.base-url}") String baseUrl
    ) {
        this.mail = mail;
        this.sender = sender;
        this.baseUrl = validateBaseUrl(baseUrl);
    }

    public void send(InvitationApiClient.Delivery delivery) {
        String link = baseUrl + "/register#" + delivery.token();

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(sender);
        message.setTo(delivery.email());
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
                DATE_FORMAT.format(delivery.expiresAt())
        ));

        mail.send(message);
    }

    private String validateBaseUrl(String value) {
        URI uri = URI.create(value);

        boolean secure = "https".equalsIgnoreCase(uri.getScheme());

        boolean local =
                "http".equalsIgnoreCase(uri.getScheme())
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
}