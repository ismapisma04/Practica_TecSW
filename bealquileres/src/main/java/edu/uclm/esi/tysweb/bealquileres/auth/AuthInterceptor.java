package edu.uclm.esi.tysweb.bealquileres.auth;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import edu.uclm.esi.tysweb.bealquileres.dto.UsuarioSesionDto;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Middleware de autenticación (RT-AUT-02, RC-SEC-02): intercepta las peticiones
 * protegidas y, ANTES de ejecutar la operación de negocio, valida el token con
 * beusu. El usuario certificado (con su municipio) queda en el atributo
 * {@link #USUARIO} de la petición para que lo usen los controladores.
 *
 * El token viaja en la cabecera estándar "Authorization: Bearer ..." (lo que envían
 * feayto y feus). Por compatibilidad (pruebas JMeter, Cucumber) se aceptan también la
 * cabecera "sessionToken", el parámetro ?sessionToken=... y la cookie.
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String USUARIO = "usuarioSesion";
    public static final String HEADER = "sessionToken";

    private final BeusuClient beusu;

    public AuthInterceptor(BeusuClient beusu) {
        this.beusu = beusu;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod()))
            return true; // preflight CORS
        UsuarioSesionDto usuario = beusu.validateSession(extractToken(request));
        request.setAttribute(USUARIO, usuario);
        return true;
    }

    static String extractToken(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth != null && auth.regionMatches(true, 0, "Bearer ", 0, 7) && !auth.substring(7).isBlank())
            return auth.substring(7).trim();
        String token = request.getHeader(HEADER);
        if (token != null && !token.isBlank()) return token;
        token = request.getParameter("sessionToken");
        if (token != null && !token.isBlank()) return token;
        if (request.getCookies() != null)
            for (Cookie c : request.getCookies())
                if (HEADER.equals(c.getName()) && !c.getValue().isBlank()) return c.getValue();
        return null;
    }
}
