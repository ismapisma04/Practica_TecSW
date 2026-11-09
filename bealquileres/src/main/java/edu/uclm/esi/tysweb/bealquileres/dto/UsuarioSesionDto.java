package edu.uclm.esi.tysweb.bealquileres.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Usuario certificado por beusu para un token de sesión válido. El municipio
 * sale SIEMPRE de aquí, nunca de lo que envíe el frontend (sección 9.1).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UsuarioSesionDto(String email, String nombre, String apellidos, String municipio,
        Double latitud, Double longitud) {
}
