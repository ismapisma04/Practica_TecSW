package edu.uclm.esi.tysweb.beusu.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Utilidades para los tokens (RC-SEC-01, RC-SEC-04).
 *
 * En la BD se guarda solo el SHA-256 del token, nunca el token en claro: quien lea la
 * tabla de usuarios no puede usar los tokens de confirmación, recuperación o sesión.
 * Basta un hash rápido porque los tokens son aleatorios y de alta entropía (UUID con
 * SecureRandom, 122 bits); las contraseñas, de baja entropía, usan BCrypt.
 */
public final class Tokens {

    private Tokens() { }

    public static String hash(String token) {
        if (token == null || token.isBlank()) return null;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest); // 64 caracteres
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }

    /** Token de "Authorization: Bearer xxx" o null si la cabecera no es de ese tipo. */
    public static String bearer(String authorization) {
        if (authorization == null) return null;
        String a = authorization.trim();
        if (a.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String t = a.substring(7).trim();
            return t.isEmpty() ? null : t;
        }
        return null;
    }

    public static String firstNonBlank(String... values) {
        for (String v : values)
            if (v != null && !v.isBlank()) return v;
        return null;
    }
}
