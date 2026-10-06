package edu.uclm.esi.tysweb.beusu.services;

import java.util.LinkedHashMap;

import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
public class IdeeClient implements MunicipioValidator {

    private final RestClient restClient;

    public IdeeClient() {
        this.restClient = RestClient.builder()
                .baseUrl("https://api-features.idee.es")
                .build();
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean exists(String municipio) {
        if (municipio == null || municipio.isBlank()) {
            return false;
        }

        try {
            LinkedHashMap<String, Object> response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/collections/address/items")
                            .queryParam("component_AddressAreaName", municipio)
                            .queryParam("f", "json")
                            .queryParam("offset", 0)
                            .queryParam("limit", 1)
                            .build())
                    .retrieve()
                    .body(LinkedHashMap.class);

            if (response == null || response.get("numberMatched") == null) {
                return false;
            }

            Integer numberMatched = Integer.parseInt(response.get("numberMatched").toString());
            return numberMatched > 0;
        } catch (RestClientException | NumberFormatException exception) {
            return false;
        }
    }
}
