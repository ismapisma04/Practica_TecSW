package edu.uclm.esi.tysweb.beusu.dto;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
/** code: código de Google Authenticator, solo si la cuenta tiene 2FA activado. */
public record LoginRequest(@NotBlank @Email String email, @NotBlank String password, Integer code) {
    public LoginRequest(String email, String password) { this(email, password, null); }
}
