package edu.uclm.esi.tysweb.simulador.services;

import java.time.Duration;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Caso de uso Dejar (RN-ALQ-03): al llegar a la estación de destino, el simulador
 * avisa a bealquileres. Si bealquileres no responde se reintenta varias veces, con
 * espera creciente (RC-REL-01, RC-DISP-01); la operación en bealquileres es idempotente.
 */
@Component
public class BealquileresNotifier {

    private static final Logger LOGGER = LoggerFactory.getLogger(BealquileresNotifier.class);
    private static final int INTENTOS = 6;

    private final RestClient rest;
    private final String apiKey;

    public BealquileresNotifier(@Value("${bealquileres.url:http://localhost:8081}") String url,
            @Value("${internal.api-key:}") String apiKey) {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(Duration.ofSeconds(2));
        f.setReadTimeout(Duration.ofSeconds(5));
        this.rest = RestClient.builder().baseUrl(url).requestFactory(f).build();
        this.apiKey = apiKey;
    }

    public void dejar(long alquilerId, double distanciaMetros, double bateria) {
        long espera = 2_000;
        for (int i = 1; i <= INTENTOS; i++) {
            try {
                rest.post().uri("/api/internal/alquileres/{id}/dejar", alquilerId)
                        .header("X-Internal-Key", apiKey)
                        .body(Map.of("distanciaMetros", distanciaMetros, "bateria", bateria))
                        .retrieve().toBodilessEntity();
                LOGGER.info("Alquiler {}: bici dejada en destino ({} m, batería {} %)", alquilerId,
                        Math.round(distanciaMetros), Math.round(bateria));
                return;
            } catch (RestClientException e) {
                LOGGER.warn("Alquiler {}: intento {}/{} de avisar a bealquileres fallido: {}",
                        alquilerId, i, INTENTOS, e.getMessage());
                try {
                    Thread.sleep(espera);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return;
                }
                espera *= 2;
            }
        }
        LOGGER.error("Alquiler {}: no se ha podido notificar la devolución a bealquileres", alquilerId);
    }
}
