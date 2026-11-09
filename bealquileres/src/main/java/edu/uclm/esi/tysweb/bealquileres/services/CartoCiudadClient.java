package edu.uclm.esi.tysweb.bealquileres.services;

import java.time.Duration;
import java.util.List;
import java.util.function.Supplier;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dto.CartoCiudadResponse;
import edu.uclm.esi.tysweb.bealquileres.dto.FeatureDto;
import tools.jackson.databind.JsonNode;

/**
 * Cliente de idee.es (puntos de interés de un municipio).
 *
 * DA-EXT-01 / RC-PER-02: tiempos máximos configurables. Si idee.es no responde
 * a tiempo se devuelve 504; si responde con error o no está disponible, 503.
 * Ninguna de las dos situaciones deja estado en BD porque las llamadas se hacen
 * ANTES de escribir nada (RC-REL-01).
 */
@Component
public class CartoCiudadClient {

    private final RestClient restClient;

    public CartoCiudadClient(@Value("${idee.url:https://api-features.idee.es}") String ideeUrl,
            @Value("${idee.connect-timeout-ms:3000}") long connectTimeoutMs,
            @Value("${idee.read-timeout-ms:30000}") long readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.restClient = RestClient.builder()
                .baseUrl(ideeUrl)
                .requestFactory(factory)
                .build();
    }

    public List<FeatureDto> load(String municipio, Integer offset, Integer limit) {
        CartoCiudadResponse response = call(() -> restClient.get()
                .uri(uriBuilder -> uriBuilder
                    .path("/collections/address/items")
                    .queryParam("component_AddressAreaName", municipio)
                    .queryParam("f", "json")
                    .queryParam("offset", offset)
                    .queryParam("limit", limit)
                    .build())
                .retrieve()
                .body(CartoCiudadResponse.class));

        if (response == null || response.features() == null)
            return List.of();

        return response.features();
    }

    public Integer getNumeroDeDirecciones(String municipio) {
        JsonNode response = call(() -> restClient.get()
                .uri(uriBuilder -> uriBuilder
                    .path("/collections/address/items")
                    .queryParam("component_AddressAreaName", municipio)
                    .queryParam("f", "json")
                    .queryParam("limit", 1)
                    .build())
                .retrieve()
                .body(JsonNode.class));

        if (response == null)
            return 0;

        return response.path("numberMatched").asInt();
    }

    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (ResourceAccessException e) {
            throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT,
                    "idee.es no responde. Inténtalo más tarde.");
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "idee.es no está disponible. Inténtalo más tarde.");
        }
    }
}
