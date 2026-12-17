package com.nucleusteq.isms.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.web.server.ResponseStatusException;

class ReferenceDataServiceTest {

    private final LocationProviderClient providerClient = mock(LocationProviderClient.class);
    private final ReferenceDataService service = new ReferenceDataService(providerClient);
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() throws Exception {
        when(providerClient.getCountryStateCatalog()).thenReturn(objectMapper.readTree("""
                {
                  "error": false,
                  "data": [
                    {
                      "iso2": "IN",
                      "name": "India",
                      "states": [
                        { "name": "Madhya Pradesh", "state_code": "MP" }
                      ]
                    },
                    { "iso2": "US", "name": "United States", "states": [] }
                  ]
                }
                """));
    }

    @Test
    void returnsCountriesAndStatesFromCatalog() {
        assertEquals(2, service.getCountries().size());
        assertEquals("IN", service.getCountries().get(0).code());
        assertEquals("Madhya Pradesh", service.getStates("in").get(0));
    }

    @Test
    void resolvesCountryAndStateNamesForCityLookups() {
        when(providerClient.getCities("India", "Madhya Pradesh"))
                .thenReturn(java.util.List.of("Bhopal", "Indore"));

        assertEquals(
                java.util.List.of("Bhopal", "Indore"),
                service.getCities("IN", "madhya pradesh")
        );
        verify(providerClient).getCities("India", "Madhya Pradesh");
    }

    @Test
    void rejectsStatesThatDoNotBelongToCountry() {
        assertThrows(
                ResponseStatusException.class,
                () -> service.getCities("IN", "California")
        );
    }
}
