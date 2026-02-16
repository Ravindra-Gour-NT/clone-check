package com.nucleusteq.isms.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.nucleusteq.isms.repository.ControlFamilyRepository;
import com.nucleusteq.isms.model.ControlFamily;
import com.nucleusteq.isms.dto.*;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ControlFamilyService {

    private final ControlFamilyRepository repository;

    public ControlFamilyResponse create(ControlFamilyRequest request) {

        ControlFamily entity = new ControlFamily();
        entity.setPolicyId(request.getPolicyId());
        entity.setName(request.getName());
        entity.setDescription(request.getDescription());

        ControlFamily saved = repository.save(entity);

        return mapToResponse(saved);
    }

    public ControlFamilyResponse getById(Long id) {
        ControlFamily entity = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Not found"));

        return mapToResponse(entity);
    }

    private ControlFamilyResponse mapToResponse(ControlFamily entity) {
        return ControlFamilyResponse.builder()
                .controlFamilyId(entity.getControlFamilyId())
                .policyId(entity.getPolicyId())
                .name(entity.getName())
                .description(entity.getDescription())
                .status(entity.getStatus())
                .createdBy(entity.getCreatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedBy(entity.getUpdatedBy())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
