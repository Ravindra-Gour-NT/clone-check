package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.OrganizationRequestDto;
import com.nucleusteq.isms.dto.OrganizationResponseDto;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.repository.OrganizationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class OrganizationService {

    private final OrganizationRepository organizationRepository;

    public OrganizationResponseDto createOrganization(
            OrganizationRequestDto requestDto
    ) {

        if (organizationRepository.existsByName(requestDto.getName())) {
            throw new IllegalArgumentException(
                    "Organization already exists with name: "
                            + requestDto.getName()
            );
        }

        Organization organization = Organization.builder()
                .name(requestDto.getName())
                .planType(requestDto.getPlanType())
                .status(requestDto.getStatus())
                .build();

        Organization saved =
                organizationRepository.save(organization);

        return mapToDto(saved);
    }

    public List<OrganizationResponseDto> getAllOrganizations() {

        return organizationRepository.findAll()
                .stream()
                .map(this::mapToDto)
                .toList();
    }

    public OrganizationResponseDto getOrganizationById(Long id) {

        Organization organization =
                organizationRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Organization not found with id: "
                                                + id
                                ));

        return mapToDto(organization);
    }


    public OrganizationResponseDto updateOrganization(
            Long id,
            OrganizationRequestDto requestDto
    ) {

        Organization organization =
                organizationRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Organization not found with id: "
                                                + id
                                ));

        organization.setName(requestDto.getName());
        organization.setPlanType(requestDto.getPlanType());
        organization.setStatus(requestDto.getStatus());

        Organization updated =
                organizationRepository.save(organization);

        return mapToDto(updated);
    }

    public void deleteOrganization(Long id) {

        Organization organization =
                organizationRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Organization not found with id: "
                                                + id
                                ));

        organizationRepository.delete(organization);
    }

    private OrganizationResponseDto mapToDto(
            Organization organization
    ) {

        return OrganizationResponseDto.builder()
                .id(organization.getId())
                .name(organization.getName())
                .planType(organization.getPlanType())
                .status(organization.getStatus())
                .createdAt(organization.getCreatedAt())
                .updatedAt(organization.getUpdatedAt())
                .build();
    }
}