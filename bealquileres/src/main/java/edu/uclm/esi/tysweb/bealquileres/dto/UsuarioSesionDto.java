package edu.uclm.esi.tysweb.bealquileres.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Usuario certificado por beusu para un token de sesión válido. El municipio, el
 * tipo de cuenta y si pagó la cuota salen SIEMPRE de aquí, nunca del frontend (sección 9.1).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UsuarioSesionDto(String email, String nombre, String apellidos, String municipio,
        Double latitud, Double longitud, String tipo, boolean cuotaPagada) {

    public boolean esCiudadano() { return "CIUDADANO".equals(tipo); }
}
