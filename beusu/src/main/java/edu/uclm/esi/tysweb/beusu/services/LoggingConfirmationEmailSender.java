package edu.uclm.esi.tysweb.beusu.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "app.email.enabled", havingValue = "false", matchIfMissing = true)
public class LoggingConfirmationEmailSender implements ConfirmationEmailSender {

    private static final Logger LOGGER = LoggerFactory.getLogger(LoggingConfirmationEmailSender.class);
    private final DevEmailInbox inbox;

    public LoggingConfirmationEmailSender(DevEmailInbox inbox) {
        this.inbox = inbox;
    }

    @Override
    public void send(String email, String confirmationToken) {
        inbox.confirmation(email, confirmationToken);
        LOGGER.info("Confirmation email queued for {}", email);
    }

    @Override
    public void sendPasswordReset(String email, String token) {
        inbox.passwordReset(email, token);
        LOGGER.info("Password reset email queued for {}", email);
    }

    @Override
    public void sendAlquilerExcedido(String email, String matricula, long minutos) {
        LOGGER.info("Rental exceeded notice queued for {} (bike {}, {} min)", email, matricula, minutos);
    }

    @Override
    public void sendAccountConfirmed(String email) {
        LOGGER.info("Account confirmation notice queued for {}", email);
    }
}
