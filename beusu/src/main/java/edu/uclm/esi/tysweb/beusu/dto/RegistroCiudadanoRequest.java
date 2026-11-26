package edu.uclm.esi.tysweb.beusu.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Registro de ciudadano: sin municipio (RN-CIU-01). "firma" es la imagen del canvas
 * en formato data URL (data:image/png;base64,...).
 */
public record RegistroCiudadanoRequest(
        @NotBlank String nombre,
        @NotBlank String apellidos,
        @NotBlank @Email String email,
        @NotBlank String pwd1,
        @NotBlank String pwd2,
        @NotBlank(message = "La firma es obligatoria") String firma) {
}
