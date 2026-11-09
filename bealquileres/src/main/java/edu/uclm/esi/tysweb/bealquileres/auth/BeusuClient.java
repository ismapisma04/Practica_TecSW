package edu.uclm.esi.tysweb.bealquileres.auth;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dto.UsuarioSesionDto;

/**
 * Cliente HTTP de beusu (RT-AUT-02). bealquileres no accede a la BD de usuarios
 * (RT-ARQ-02): pregunta a beusu por la validez del token y obtiene el usuario.
 *
 * DA-EXT-01: la llamada tiene tiempos máximos configurables (RC-PER-02). Si beusu
 * no responde se devuelve 503 sin dejar estado parcial y sin reiniciar nada
 * (RC-DISP-01/02): la siguiente petición vuelve a intentarlo.
 */
@Component
public class BeusuClient {

    private final RestClient restClient;

    public BeusuClient(@Value("${beusu.url:http://localhost:8080}") String beusuUrl,
            @Value("${beusu.connect-timeout-ms:2000}") long connectTimeoutMs,
            @Value("${beusu.read-timeout-ms:3000}") long readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.restClient = RestClient.builder()
                .baseUrl(beusuUrl)
                .requestFactory(factory)
                .build();
    }

    public UsuarioSesionDto validateSession(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank())
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Falta el token de sesión");
        try {
            UsuarioSesionDto usuario = restClient.get()
                    .uri(uri -> uri.path("/users/validateSession").queryParam("sessionToken", sessionToken).build())
                    .retrieve()
                    .onStatus(HttpStatusCode::is4xxClientError, (request, response) -> {
                        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión no válida o caducada");
                    })
                    .body(UsuarioSesionDto.class);
            if (usuario == null)
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión no válida o caducada");
            return usuario;
        } catch (ResponseStatusException e) {
            throw e;
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "El servicio de usuarios no está disponible. Inténtalo más tarde.");
        }
    }
}
