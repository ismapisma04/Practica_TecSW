package edu.uclm.esi.tysweb.bealquileres.simulador;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

/** bealquileres -> simulador (HTTP, como en la vista general del enunciado). */
@Component
public class SimuladorClient {

    public record Punto(double latitud, double longitud, String nombre) { }

    public record RutaRequest(Long alquilerId, long matricula, String municipio,
            Punto origen, Punto destino, double bateria) { }

    private final RestClient rest;

    public SimuladorClient(@Value("${simulador.url:http://localhost:8082}") String url,
            @Value("${simulador.connect-timeout-ms:2000}") long connect,
            @Value("${simulador.read-timeout-ms:20000}") long read) {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(Duration.ofMillis(connect));
        f.setReadTimeout(Duration.ofMillis(read));
        this.rest = RestClient.builder().baseUrl(url).requestFactory(f).build();
    }

    /** Paso 8 de Alquilar: el simulador calcula la ruta y pone la bici en marcha. */
    public void iniciarRuta(RutaRequest req) {
        try {
            rest.post().uri("/simulador/alquileres").body(req).retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "El simulador no ha podido iniciar el trayecto. Inténtalo de nuevo.");
        }
    }

    /** Bicis en circulación en un municipio. Lista vacía si el simulador no responde. */
    public List<Map<String, Object>> vehiculosEnCirculacion(String municipio) {
        try {
            List<Map<String, Object>> r = rest.get().uri("/simulador/getVehiculos/{c}", municipio)
                    .retrieve().body(new ParameterizedTypeReference<List<Map<String, Object>>>() { });
            return r == null ? List.of() : r;
        } catch (RestClientException e) {
            return null; // null = simulador no disponible (lo indica el mapa)
        }
    }
}
