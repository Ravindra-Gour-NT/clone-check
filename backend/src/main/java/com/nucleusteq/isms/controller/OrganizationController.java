package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.OrganizationRequestDto;
import com.nucleusteq.isms.dto.OrganizationResponseDto;
import com.nucleusteq.isms.service.OrganizationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/organizations")
@RequiredArgsConstructor
public class OrganizationController {

    private final OrganizationService organizationService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrganizationResponseDto createOrganization(
            @Valid @RequestBody
            OrganizationRequestDto requestDto
    ) {

        return organizationService
                .createOrganization(requestDto);
    }

    @GetMapping
    public List<OrganizationResponseDto>
    getAllOrganizations() {

        return organizationService
                .getAllOrganizations();
    }

    @GetMapping("/{id}")
    public OrganizationResponseDto getOrganizationById(
            @PathVariable Long id
    ) {

        return organizationService
                .getOrganizationById(id);
    }

    @PutMapping("/{id}")
    public OrganizationResponseDto updateOrganization(
            @PathVariable Long id,
            @Valid @RequestBody
            OrganizationRequestDto requestDto
    ) {

        return organizationService
                .updateOrganization(id, requestDto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteOrganization(
            @PathVariable Long id
    ) {

        organizationService.deleteOrganization(id);
    }
}