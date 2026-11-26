package edu.uclm.esi.tysweb.bealquileres.services;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.RutaAPieDto;
import tools.jackson.databind.JsonNode;

/**
 * Ruta CAMINANDO entre dos puntos (punto extra de feus). Usa OSRM con el perfil
 * "foot" (servidor público de FOSSGIS sobre datos de OpenStreetMap).
 *
 * No se usa CartoCiudad porque su API de rutas ignora vehicle=WALK y devuelve la
 * misma ruta que en coche.
 *
 * DA-EXT-01 / RC-PER-02: tiempos máximos configurables. Si el servicio no responde a
 * tiempo, 504; si responde con error o sin ruta, 503. No escribe nada en BD.
 */
@Component
public class RutaAPieClient {

    private final RestClient restClient;

    public RutaAPieClient(@Value("${rutas.url:https://routing.openstreetmap.de/routed-foot}") String url,
            @Value("${rutas.connect-timeout-ms:3000}") long connectTimeoutMs,
            @Value("${rutas.read-timeout-ms:8000}") long readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.restClient = RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    public RutaAPieDto ruta(double latOrigen, double lonOrigen, double latDestino, double lonDestino) {
        // OSRM espera "lon,lat;lon,lat"
        String coordenadas = String.format(Locale.ROOT, "%.6f,%.6f;%.6f,%.6f",
                lonOrigen, latOrigen, lonDestino, latDestino);
        JsonNode respuesta;
        try {
            respuesta = restClient.get()
                    .uri(b -> b.path("/route/v1/foot/" + coordenadas)
                            .queryParam("overview", "full")
                            .queryParam("geometries", "geojson")
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
        } catch (ResourceAccessException e) {
            throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT,
                    "El servicio de rutas no responde. Inténtalo más tarde.");
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "El servicio de rutas no está disponible. Inténtalo más tarde.");
        }

        if (respuesta == null || !"Ok".equals(respuesta.path("code").asString())
                || respuesta.path("routes").isEmpty())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "No se ha encontrado una ruta a pie hasta la estación");

        JsonNode ruta = respuesta.path("routes").get(0);
        List<double[]> puntos = new ArrayList<>();
        // GeoJSON da [lon, lat]; al front se le devuelve [lat, lon], que es lo que usa Leaflet
        for (JsonNode p : ruta.path("geometry").path("coordinates"))
            puntos.add(new double[] { p.get(1).asDouble(), p.get(0).asDouble() });
        return new RutaAPieDto(ruta.path("distance").asDouble(), ruta.path("duration").asDouble(), puntos);
    }
}
