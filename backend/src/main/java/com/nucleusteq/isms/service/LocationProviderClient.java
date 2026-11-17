package com.nucleusteq.isms.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.nucleusteq.isms.config.CacheConfig;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class LocationProviderClient {

    private static final String COUNTRIES_API =
            "https://countriesnow.space/api/v0.1";

    private final RestTemplate restTemplate;

    public LocationProviderClient(RestTemplateBuilder builder) {
        this.restTemplate = builder
                .setConnectTimeout(Duration.ofSeconds(3))
                .setReadTimeout(Duration.ofSeconds(5))
                .build();
    }

    @Cacheable(cacheNames = CacheConfig.CACHE_LOCATION_CATALOG, key = "'countries-states'")
    public JsonNode getCountryStateCatalog() {
        JsonNode response = getJson(COUNTRIES_API + "/countries/states");
        if (response.path("error").asBoolean(true) || !response.path("data").isArray()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Location provider returned an invalid country and state catalog"
            );
        }
        return response;
    }

    @Cacheable(
            cacheNames = CacheConfig.CACHE_LOCATION_CITIES,
            key = "#countryName.toLowerCase() + ':' + (#stateName == null ? '' : #stateName.toLowerCase())"
    )
    public List<String> getCities(String countryName, String stateName) {
        String path = stateName == null || stateName.isBlank()
                ? "/countries/cities"
                : "/countries/state/cities";
        Map<String, String> request = stateName == null || stateName.isBlank()
                ? Map.of("country", countryName)
                : Map.of("country", countryName, "state", stateName);

        JsonNode response;
        try {
            response = restTemplate.postForObject(COUNTRIES_API + path, request, JsonNode.class);
        } catch (RestClientException exception) {
            throw providerUnavailable(exception);
        }

        if (response == null
                || response.path("error").asBoolean(true)
                || !response.path("data").isArray()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Location provider could not return cities for the selected location"
            );
        }

        List<String> cities = new ArrayList<>();
        response.path("data").forEach(city -> {
            if (city.isTextual() && !city.asText().isBlank()) {
                cities.add(city.asText());
            }
        });
        return cities;
    }

    private JsonNode getJson(String url) {
        try {
            JsonNode response = restTemplate.getForObject(url, JsonNode.class);
            if (response == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Location provider returned an empty response"
                );
            }
            return response;
        } catch (RestClientException exception) {
            throw providerUnavailable(exception);
        }
    }

    private ResponseStatusException providerUnavailable(RestClientException exception) {
        return new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Location data provider is temporarily unavailable",
                exception
        );
    }
}
