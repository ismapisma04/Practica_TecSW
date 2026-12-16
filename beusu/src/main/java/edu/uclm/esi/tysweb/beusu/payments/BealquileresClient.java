package edu.uclm.esi.tysweb.beusu.payments;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.beusu.dto.PagoDtos.CompraInfo;

/**
 * beusu -> bealquileres (mensaje 4.3.1.2 del anexo: "asignar bicicletas al municipio").
 * Se autentica con una clave compartida entre backends (cabecera X-Internal-Key).
 */
@Component
public class BealquileresClient {

    public static final String HEADER = "X-Internal-Key";

    private final RestClient rest;
    private final String apiKey;

    public BealquileresClient(@Value("${bealquileres.url:http://localhost:8081}") String url,
            @Value("${internal.api-key:}") String apiKey) {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(Duration.ofSeconds(2));
        f.setReadTimeout(Duration.ofSeconds(5));
        this.rest = RestClient.builder().baseUrl(url).requestFactory(f).build();
        this.apiKey = apiKey;
    }

    public CompraInfo getCompra(String compraId) {
        return call(() -> rest.get().uri("/api/internal/compras/{id}", compraId)
                .header(HEADER, apiKey).retrieve()
                .onStatus(s -> s.value() == 401, (req, res) -> {
                    // bealquileres rechaza la clave interna: no es culpa del usuario
                    throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                            "beusu y bealquileres no comparten la misma internal.api-key (revisa secrets.properties)");
                })
                .onStatus(HttpStatusCode::is4xxClientError, (req, res) -> {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La compra no existe");
                })
                .body(CompraInfo.class));
    }

    /**
     * Renueva la preasignación antes de cobrar (anexo 11.3, RN-COM-02): bealquileres
     * comprueba que sigue vigente y le da otros N minutos desde ahora. Así no se cobra
     * por unas bicis cuya reserva está a punto de caducar. 409 si ya caducó.
     */
    public CompraInfo renovarCompra(String compraId) {
        return call(() -> rest.post().uri("/api/internal/compras/{id}/renovar", compraId)
                .header(HEADER, apiKey).retrieve()
                .onStatus(s -> s.value() == 401, (req, res) -> {
                    throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                            "beusu y bealquileres no comparten la misma internal.api-key (revisa secrets.properties)");
                })
                .onStatus(s -> s.value() == 409, (req, res) -> {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "La reserva de bicicletas ha caducado. Vuelve a comprarlas.");
                })
                .onStatus(HttpStatusCode::is4xxClientError, (req, res) -> {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La compra no existe");
                })
                .body(CompraInfo.class));
    }

    /** Devuelve false si la preasignación ya no se puede confirmar (409). */
    public boolean confirmarCompra(String compraId) {
        Boolean ok = call(() -> rest.post().uri("/api/internal/compras/{id}/confirmar", compraId)
                .header(HEADER, apiKey).retrieve()
                .onStatus(s -> s.value() == 401, (req, res) -> {
                    throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                            "beusu y bealquileres no comparten la misma internal.api-key (revisa secrets.properties)");
                })
                .onStatus(s -> s.value() == 409, (req, res) -> { })
                .toEntity(Void.class).getStatusCode().is2xxSuccessful());
        return Boolean.TRUE.equals(ok);
    }

    private static <T> T call(java.util.function.Supplier<T> s) {
        try {
            return s.get();
        } catch (ResponseStatusException e) {
            throw e;
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "El servicio de alquileres no está disponible. Inténtalo más tarde.");
        }
    }
}
