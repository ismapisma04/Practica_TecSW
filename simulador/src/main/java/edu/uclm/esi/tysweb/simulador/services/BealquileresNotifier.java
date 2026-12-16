package edu.uclm.esi.tysweb.simulador.services;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import jakarta.annotation.PostConstruct;

/**
 * Caso de uso Dejar (RN-ALQ-03): al llegar a la estación de destino, el simulador
 * avisa a bealquileres. La operación en bealquileres es idempotente, así que se puede
 * reintentar sin miedo a procesar dos veces la misma devolución.
 *
 * Si bealquileres no responde (RC-REL-01, RC-DISP-01):
 *  1. se reintenta unas cuantas veces con espera creciente (2, 4, 8... s);
 *  2. si sigue sin responder, la devolución se GUARDA en la BD que comparte con
 *     bealquileres (tabla notificacion_pendiente) y una tarea periódica la vuelve a
 *     enviar hasta que bealquileres la acepte. Así no se pierde aunque el simulador
 *     se reinicie.
 */
@Component
public class BealquileresNotifier {

    private static final Logger LOGGER = LoggerFactory.getLogger(BealquileresNotifier.class);
    private static final int INTENTOS = 4;

    private final RestClient rest;
    private final String apiKey;
    private final JdbcTemplate jdbc;

    public BealquileresNotifier(@Value("${bealquileres.url:http://localhost:8081}") String url,
            @Value("${internal.api-key:}") String apiKey, JdbcTemplate jdbc) {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(Duration.ofSeconds(2));
        f.setReadTimeout(Duration.ofSeconds(5));
        this.rest = RestClient.builder().baseUrl(url).requestFactory(f).build();
        this.apiKey = apiKey;
        this.jdbc = jdbc;
    }

    /** El simulador no gestiona el esquema (ddl-auto=none): crea su propia tabla si falta. */
    @PostConstruct
    void crearTabla() {
        try {
            jdbc.execute("""
                CREATE TABLE IF NOT EXISTS notificacion_pendiente (
                  alquiler_id BIGINT PRIMARY KEY,
                  distancia_metros DOUBLE NOT NULL,
                  bateria DOUBLE NOT NULL,
                  intentos INT NOT NULL DEFAULT 0,
                  creada TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                )""");
        } catch (DataAccessException e) {
            LOGGER.warn("No se ha podido crear la tabla notificacion_pendiente: {}", e.getMessage());
        }
    }

    public void dejar(long alquilerId, double distanciaMetros, double bateria) {
        long espera = 2_000;
        for (int i = 1; i <= INTENTOS; i++) {
            if (enviar(alquilerId, distanciaMetros, bateria)) {
                LOGGER.info("Alquiler {}: bici dejada en destino ({} m, batería {} %)", alquilerId,
                        Math.round(distanciaMetros), Math.round(bateria));
                return;
            }
            LOGGER.warn("Alquiler {}: intento {}/{} de avisar a bealquileres fallido", alquilerId, i, INTENTOS);
            if (i == INTENTOS) break;
            try {
                Thread.sleep(espera);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            }
            espera *= 2;
        }
        guardarPendiente(alquilerId, distanciaMetros, bateria);
    }

    private boolean enviar(long alquilerId, double distanciaMetros, double bateria) {
        try {
            rest.post().uri("/api/internal/alquileres/{id}/dejar", alquilerId)
                    .header("X-Internal-Key", apiKey)
                    .body(Map.of("distanciaMetros", distanciaMetros, "bateria", bateria))
                    .retrieve().toBodilessEntity();
            return true;
        } catch (RestClientException e) {
            return false;
        }
    }

    private void guardarPendiente(long alquilerId, double distanciaMetros, double bateria) {
        try {
            jdbc.update("""
                INSERT INTO notificacion_pendiente (alquiler_id, distancia_metros, bateria)
                VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE distancia_metros = VALUES(distancia_metros), bateria = VALUES(bateria)
                """, alquilerId, distanciaMetros, bateria);
            LOGGER.warn("Alquiler {}: bealquileres no responde; devolución guardada para reintentarla", alquilerId);
        } catch (DataAccessException e) {
            LOGGER.error("Alquiler {}: no se ha podido notificar ni guardar la devolución: {}", alquilerId, e.getMessage());
        }
    }

    /** Cada 30 s se reenvían las devoluciones pendientes; las aceptadas se borran. */
    @Scheduled(fixedDelay = 30_000, initialDelay = 15_000)
    public void reintentarPendientes() {
        List<Map<String, Object>> pendientes;
        try {
            pendientes = jdbc.queryForList(
                    "SELECT alquiler_id, distancia_metros, bateria FROM notificacion_pendiente ORDER BY creada");
        } catch (DataAccessException e) {
            return; // BD no disponible: se intentará en la siguiente pasada
        }
        for (Map<String, Object> p : pendientes) {
            long id = ((Number) p.get("alquiler_id")).longValue();
            double metros = ((Number) p.get("distancia_metros")).doubleValue();
            double bateria = ((Number) p.get("bateria")).doubleValue();
            if (enviar(id, metros, bateria)) {
                jdbc.update("DELETE FROM notificacion_pendiente WHERE alquiler_id = ?", id);
                LOGGER.info("Alquiler {}: devolución pendiente notificada a bealquileres", id);
            } else {
                jdbc.update("UPDATE notificacion_pendiente SET intentos = intentos + 1 WHERE alquiler_id = ?", id);
            }
        }
    }
}
