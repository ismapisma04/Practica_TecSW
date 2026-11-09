package edu.uclm.esi.tysweb.beusu.services;

import java.time.Duration;
import java.util.LinkedHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

/**
 * Valida con idee.es que el municipio existe (RN-CUE-02).
 *
 * DA-EXT-01: "el municipio no existe" (404) y "idee.es no está disponible" son
 * situaciones distintas. Si idee.es falla o tarda más de lo configurado se lanza
 * 503/504 en lugar de decir que el municipio no existe (RC-DISP-01, RC-PER-02).
 */
@Service
public class IdeeClient implements MunicipioValidator {

    private final RestClient restClient;

    public IdeeClient(@Value("${idee.url:https://api-features.idee.es}") String ideeUrl,
            @Value("${idee.connect-timeout-ms:3000}") long connectTimeoutMs,
            @Value("${idee.read-timeout-ms:20000}") long readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.restClient = RestClient.builder()
                .baseUrl(ideeUrl)
                .requestFactory(factory)
                .build();
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean exists(String municipio) {
        if (municipio == null || municipio.isBlank()) {
            return false;
        }

        LinkedHashMap<String, Object> response;
        try {
            response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/collections/address/items")
                            .queryParam("component_AddressAreaName", municipio)
                            .queryParam("f", "json")
                            .queryParam("offset", 0)
                            .queryParam("limit", 1)
                            .build())
                    .retrieve()
                    .body(LinkedHashMap.class);
        } catch (ResourceAccessException e) {
            throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT,
                    "No se ha podido validar el municipio: idee.es no responde. Inténtalo más tarde.");
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "No se ha podido validar el municipio: idee.es no está disponible. Inténtalo más tarde.");
        }

        if (response == null || response.get("numberMatched") == null) {
            return false;
        }
        try {
            return Integer.parseInt(response.get("numberMatched").toString()) > 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
