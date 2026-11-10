package edu.uclm.esi.tysweb.bealquileres.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Protege /api/internal/**: solo lo pueden llamar los otros backends (beusu al
 * confirmar un pago, el simulador al dejar una bici), con la clave compartida.
 */
@Component
public class InternalKeyInterceptor implements HandlerInterceptor {

    public static final String HEADER = "X-Internal-Key";
    private final byte[] clave;

    public InternalKeyInterceptor(@Value("${internal.api-key:}") String clave) {
        this.clave = clave.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String recibida = request.getHeader(HEADER);
        // Comparación en tiempo constante; sin clave configurada se rechaza todo
        if (clave.length == 0 || recibida == null
                || !MessageDigest.isEqual(clave, recibida.getBytes(StandardCharsets.UTF_8)))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Clave interna no válida");
        return true;
    }
}
