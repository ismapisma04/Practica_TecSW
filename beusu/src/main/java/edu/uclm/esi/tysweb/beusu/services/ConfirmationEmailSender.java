package edu.uclm.esi.tysweb.beusu.services;

public interface ConfirmationEmailSender {

    void send(String email, String confirmationToken);
    default void sendPasswordReset(String email, String token) { }
    default void sendAccountConfirmed(String email) { }

    /** Variantes que distinguen empleado de ayuntamiento y ciudadano (textos y enlaces). */
    default void send(String email, String confirmationToken, boolean ciudadano) { send(email, confirmationToken); }
    default void sendPasswordReset(String email, String token, boolean ciudadano) { sendPasswordReset(email, token); }
}
