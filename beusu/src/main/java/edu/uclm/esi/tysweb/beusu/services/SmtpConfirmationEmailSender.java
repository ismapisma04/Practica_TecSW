package edu.uclm.esi.tysweb.beusu.services;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "app.email.enabled", havingValue = "true")
public class SmtpConfirmationEmailSender implements ConfirmationEmailSender {

    private final JavaMailSender mailSender;
    private final String from;
    private final String confirmationUrl;
    private final String loginUrl;
    private final String passwordResetUrl;

    public SmtpConfirmationEmailSender(
            JavaMailSender mailSender,
            @Value("${app.email.from}") String from,
            @Value("${app.email.confirmation-url}") String confirmationUrl,
            @Value("${app.email.login-url}") String loginUrl,
            @Value("${app.email.password-reset-url}") String passwordResetUrl) {
        this.mailSender = mailSender;
        this.from = from;
        this.confirmationUrl = confirmationUrl;
        this.loginUrl = loginUrl;
        this.passwordResetUrl = passwordResetUrl;
    }

    @Override
    public void send(String email, String confirmationToken) {
        send(email, confirmationToken, false);
    }

    @Override
    public void send(String email, String confirmationToken, boolean ciudadano) {
        // "f=c": si el enlace falla (caducado, ya usado...), beusu sabe a qué front mandar al usuario
        String confirmationLink = confirmationUrl + "?token="
                + URLEncoder.encode(confirmationToken, StandardCharsets.UTF_8)
                + (ciudadano ? "&f=c" : "");

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject("Confirma tu cuenta de TySWeb");
        message.setText("""
                Hola:

                Hemos recibido una solicitud para crear tu cuenta de %s.
                Confirma tu dirección de correo electrónico usando este enlace:

                %s

                El enlace caduca en 24 horas.
                Si no has solicitado esta cuenta, ignora este mensaje.
                """.formatted(ciudadano ? "ciudadano en eBici" : "empleado de ayuntamiento", confirmationLink));
        mailSender.send(message);
    }

    @Override
    public void sendPasswordReset(String email, String token) {
        sendPasswordReset(email, token, false);
    }

    @Override
    public void sendPasswordReset(String email, String token, boolean ciudadano) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from); message.setTo(email);
        message.setSubject("Nueva contraseña de TySWeb");
        message.setText("Cambia tu contraseña siguiendo este enlace:\n" +
                passwordResetUrl + "?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8)
                + (ciudadano ? "&f=c" : ""));
        mailSender.send(message);
    }

    @Override
    public void sendAlquilerExcedido(String email, String matricula, long minutos) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from); message.setTo(email);
        message.setSubject("Tu alquiler de eBici ha superado el tiempo máximo");
        message.setText("Hola:\n\nLlevas más de " + minutos + " minutos con la bicicleta " + matricula
                + ".\nEl alquiler se ha marcado como excedido. Dirígete a la estación de destino para terminarlo.");
        mailSender.send(message);
    }

    @Override
    public void sendAccountConfirmed(String email) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from); message.setTo(email);
        message.setSubject("Cuenta confirmada");
        message.setText("Tu cuenta ha sido confirmada correctamente. Ya puedes iniciar sesión.");
        mailSender.send(message);
    }
}
