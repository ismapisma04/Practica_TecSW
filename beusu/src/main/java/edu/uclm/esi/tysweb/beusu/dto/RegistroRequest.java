package edu.uclm.esi.tysweb.beusu.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record RegistroRequest(
        @NotBlank String nombre,
        @NotBlank String apellidos,
        @NotBlank @Email String email,
        @NotBlank String municipio,
        @NotNull Double latitud,
        @NotNull Double longitud,
        @NotBlank String pwd1,
        @NotBlank String pwd2) {
}
