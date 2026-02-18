package com.nucleusteq.isms.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.nucleusteq.isms.repository.ControlFamilyRepository;
import com.nucleusteq.isms.model.ControlFamily;
import com.nucleusteq.isms.dto.*;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ControlFamilyService {

    private final ControlFamilyRepository repository;

    public ControlFamilyResponse create(ControlFamilyRequest request){
        if(repository.existsByPolicyIdAndName(request.getPolicyId(), request.getName())) {
            throw new IllegalArgumentException(("Control family exists with this name and policyId"));
        }

        ControlFamily entity = new ControlFamily();
        entity.setPolicyId(request.getPolicyId());
        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
//        entity.setStatus(ControlFamily.Status.ACTIVE); //setting the default status to be active
        entity.setCreatedBy(1L); //dynamic value needed
        entity.setUpdatedBy(1L);

        ControlFamily saved = repository.save(entity);

        return mapToResponse(saved);


    }

    public ControlFamilyResponse getById(Long id) {
        ControlFamily entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Control family not found"));
        return mapToResponse(entity);
    }

    @Transactional
    public ControlFamilyResponse update(Long id, ControlFamilyRequest request) {
        ControlFamily entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Control family now found"));
        entity.setPolicyId(request.getPolicyId());
        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        entity.setUpdatedBy(1L);
        entity.setUpdatedAt(LocalDateTime.now());

        ControlFamily updated = repository.save(entity);

        return mapToResponse(updated);
    }


//    @Transactional
//    public ControlFamilyResponse toggleStatus(Long id, String status) {
//        ControlFamily entity = repository.findById(id)
//                .orElseThrow(() -> new ResourceNotFoundException("Control family not found"));
//
//        // Use the fromString method to handle case-insensitive status
//        ControlFamily.Status newStatus = ControlFamily.Status.fromString(status);
//
//        entity.setStatus(newStatus);
//        entity.setUpdatedBy(1L);
//        entity.setUpdatedAt(LocalDateTime.now());
//
//        ControlFamily updated = repository.save(entity);
//
//        return mapToResponse(updated);
//    }



    @Transactional
    public void delete(Long id) {
        ControlFamily entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Control family not found"));
        repository.delete(entity);
    }


    public List<ControlFamilyResponse> listAll() {
        List<ControlFamily> entities = repository.findAll();
        return entities.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }


    private ControlFamilyResponse mapToResponse(ControlFamily entity){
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
