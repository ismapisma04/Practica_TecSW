package edu.uclm.esi.tysweb.beusu.services;

public interface ConfirmationEmailSender {

    void send(String email, String confirmationToken);
    default void sendPasswordReset(String email, String token) { }
    default void sendAccountConfirmed(String email) { }
}
