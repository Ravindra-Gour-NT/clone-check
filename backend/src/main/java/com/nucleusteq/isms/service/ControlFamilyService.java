package com.nucleusteq.isms.service;

import com.nucleusteq.isms.model.Policy;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.PolicyRepository;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.utils.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.nucleusteq.isms.repository.ControlFamiliesRepository;
import com.nucleusteq.isms.model.ControlFamilies;
import com.nucleusteq.isms.dto.*;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ControlFamilyService {
    private final UserRepository userRepository;
    private final PolicyRepository policyRepository;
    private final ControlFamiliesRepository repository;

    public ControlFamilyResponse create(ControlFamilyRequest request){
        if(repository.existsByPolicyPolicyIdAndName(request.getPolicyId(), request.getName())) {
            throw new IllegalArgumentException(("Control family exists with this name and policyId"));
        }

        Policy policy = policyRepository.findById(request.getPolicyId())
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));

        String email = SecurityUtils.getCurrentUserEmail();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        ControlFamilies entity = new ControlFamilies();
        entity.setPolicy(policy);
        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        entity.setCreatedBy(user);
        entity.setUpdatedBy(user);

        ControlFamilies saved = repository.save(entity);

        return mapToResponse(saved);


    }

    public ControlFamilyResponse getById(Long id) {
        ControlFamilies entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Control family not found"));
        return mapToResponse(entity);
    }

    @Transactional
    public ControlFamilyResponse update(Long id, ControlFamilyRequest request) {
        ControlFamilies entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Control family now found"));

        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        String email = SecurityUtils.getCurrentUserEmail();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        entity.setUpdatedBy(user);
        entity.setUpdatedAt(LocalDateTime.now());

        ControlFamilies updated = repository.save(entity);

        return mapToResponse(updated);
    }

    @Transactional
    public ControlFamilyResponse toggleStatus(Long id) {

        ControlFamilies entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Control family not found"));

        if(entity.getStatus() == ControlFamilies.Status.ACTIVE)
            entity.setStatus(ControlFamilies.Status.INACTIVE);
        else
            entity.setStatus(ControlFamilies.Status.ACTIVE);

        repository.save(entity);

        return mapToResponse(entity);
    }

    @Transactional
    public void delete(Long id) {
        ControlFamilies entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Control family not found"));

        if (!entity.getControls().isEmpty()) {
            throw new ResourceNotFoundException("Cannot delete family with assigned controls");
        }
        repository.delete(entity);
    }

    public List<ControlFamilyResponse> listAll() {
        List<ControlFamilies> entities = repository.findAll();
        return entities.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private ControlFamilyResponse mapToResponse(ControlFamilies entity){
        return ControlFamilyResponse.builder()
                .controlFamilyId(entity.getControlFamilyId())
                .policyId(entity.getPolicy().getPolicyId())
                .name(entity.getName())
                .description(entity.getDescription())
                .createdBy(entity.getCreatedBy().getUserId())
                .status(entity.getStatus().name())
                .createdAt(entity.getCreatedAt())
                .updatedBy(entity.getUpdatedBy().getUserId())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}