package edu.uclm.esi.tysweb.beusu.dto;

/**
 * Respuesta del login (RT-AUT-01). Si la cuenta tiene 2FA y no se ha enviado el
 * código, requires2FA = true y NO hay sessionToken: hay que repetir el login con el código.
 */
public record LoginResponse(String sessionToken, String nombre, String email, String tipo, boolean requires2FA) {
}
