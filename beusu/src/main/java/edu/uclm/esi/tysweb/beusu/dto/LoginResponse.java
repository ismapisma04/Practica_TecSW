package edu.uclm.esi.tysweb.beusu.dto;

/**
 * Respuesta del login (RT-AUT-01): el token de sesión y el nombre, para que el
 * frontend pueda saludar sin hacer otra petición.
 */
public record LoginResponse(String sessionToken, String nombre, String email) {
}
