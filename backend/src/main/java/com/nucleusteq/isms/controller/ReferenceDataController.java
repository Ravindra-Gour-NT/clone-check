package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.CountryOption;
import com.nucleusteq.isms.service.ReferenceDataService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/reference-data")
@RequiredArgsConstructor
public class ReferenceDataController {

    private final ReferenceDataService referenceDataService;

    @GetMapping("/countries")
    public List<CountryOption> getCountries() {
        return referenceDataService.getCountries();
    }

    @GetMapping("/countries/{countryCode}/states")
    public List<String> getStates(@PathVariable String countryCode) {
        return referenceDataService.getStates(countryCode);
    }

    @GetMapping("/countries/{countryCode}/cities")
    public List<String> getCities(
            @PathVariable String countryCode,
            @RequestParam(required = false) String state
    ) {
        return referenceDataService.getCities(countryCode, state);
    }

}
