package edu.uclm.esi.tysweb.beusu.dto;

import edu.uclm.esi.tysweb.beusu.model.User;

/**
 * Datos del usuario asociados a un token de sesión válido. Es lo que devuelve
 * /users/validateSession, tanto al auto-login de feayto como a bealquileres
 * (que obtiene de aquí el municipio certificado, sección 9.1). Nunca incluye
 * contraseña ni tokens.
 */
public record UsuarioSesionDto(String email, String nombre, String apellidos, String municipio,
        Double latitud, Double longitud) {

    public static UsuarioSesionDto of(User user) {
        return new UsuarioSesionDto(user.getEmail(), user.getNombre(), user.getApellidos(),
                user.getMunicipio(), user.getLatitud(), user.getLongitud());
    }
}
