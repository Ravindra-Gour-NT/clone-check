package com.nucleusteq.isms.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.nucleusteq.isms.dto.CountryOption;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ReferenceDataService {

    private final LocationProviderClient locationProviderClient;

    public List<CountryOption> getCountries() {
        List<CountryOption> countries = new ArrayList<>();
        getCatalogData().forEach(country -> {
            String code = country.path("iso2").asText("").toUpperCase(Locale.ROOT);
            String name = country.path("name").asText("").trim();
            if (code.matches("[A-Z]{2}") && !name.isBlank()) {
                countries.add(new CountryOption(code, name));
            }
        });
        countries.sort(Comparator.comparing(CountryOption::name, String.CASE_INSENSITIVE_ORDER));
        return countries;
    }

    public List<String> getStates(String countryCode) {
        return getCountry(countryCode)
                .path("states")
                .findValuesAsText("name")
                .stream()
                .filter(name -> !name.isBlank())
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }

    public List<String> getCities(String countryCode, String stateName) {
        JsonNode country = getCountry(countryCode);
        String countryName = country.path("name").asText();
        String normalizedState = stateName == null ? "" : stateName.trim();

        if (!normalizedState.isBlank()) {
            String requestedState = normalizedState;
            Optional<String> selectedState = getStates(countryCode).stream()
                    .filter(state -> state.equalsIgnoreCase(requestedState))
                    .findFirst();
            if (selectedState.isEmpty()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Select a state from the selected country's list"
                );
            }
            normalizedState = selectedState.get();
        }

        return locationProviderClient.getCities(
                countryName,
                normalizedState.isBlank() ? null : normalizedState
        );
    }

    private JsonNode getCountry(String countryCode) {
        String normalizedCode = countryCode == null
                ? ""
                : countryCode.trim().toUpperCase(Locale.ROOT);
        if (!normalizedCode.matches("[A-Z]{2}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid country code is required");
        }

        for (JsonNode country : getCatalogData()) {
            if (country.path("iso2").asText().equalsIgnoreCase(countryCode)) {
                return country;
            }
        }
        throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Country was not found in the location catalog"
        );
    }

    private JsonNode getCatalogData() {
        return locationProviderClient.getCountryStateCatalog().path("data");
    }
}
