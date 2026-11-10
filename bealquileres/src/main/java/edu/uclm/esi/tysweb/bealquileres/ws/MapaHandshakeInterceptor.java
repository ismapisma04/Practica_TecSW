package edu.uclm.esi.tysweb.bealquileres.ws;

import java.util.Map;

import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import edu.uclm.esi.tysweb.bealquileres.auth.BeusuClient;
import edu.uclm.esi.tysweb.bealquileres.auth.Roles;
import edu.uclm.esi.tysweb.bealquileres.dto.UsuarioSesionDto;

/**
 * Antes de abrir el WebSocket se valida el token con beusu (RC-SEC-02). El
 * municipio que se va a mostrar es el certificado por beusu (sección 9.1).
 * Un navegador no puede poner cabeceras en un WebSocket: el token va en ?sessionToken=.
 */
@Component
public class MapaHandshakeInterceptor implements HandshakeInterceptor {

    public static final String MUNICIPIO = "municipio";
    private final BeusuClient beusu;

    public MapaHandshakeInterceptor(BeusuClient beusu) {
        this.beusu = beusu;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
            WebSocketHandler wsHandler, Map<String, Object> attributes) {
        String token = UriComponentsBuilder.fromUri(request.getURI()).build()
                .getQueryParams().getFirst("sessionToken");
        try {
            UsuarioSesionDto u = beusu.validateSession(token);
            attributes.put(MUNICIPIO, Roles.municipioDeEmpleado(u));
            attributes.put("centroLat", u.latitud());
            attributes.put("centroLon", u.longitud());
            return true;
        } catch (RuntimeException e) {
            response.setStatusCode(org.springframework.http.HttpStatus.UNAUTHORIZED);
            return false;
        }
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
            WebSocketHandler wsHandler, Exception exception) { }
}
