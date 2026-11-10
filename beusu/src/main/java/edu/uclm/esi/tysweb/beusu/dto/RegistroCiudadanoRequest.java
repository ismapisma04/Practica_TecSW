package edu.uclm.esi.tysweb.beusu.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Registro de ciudadano: sin municipio (RN-CIU-01). */
public record RegistroCiudadanoRequest(
        @NotBlank String nombre,
        @NotBlank String apellidos,
        @NotBlank @Email String email,
        @NotBlank String pwd1,
        @NotBlank String pwd2) {
}
