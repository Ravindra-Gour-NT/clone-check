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
import com.nucleusteq.isms.service.AuditService;
import com.nucleusteq.isms.utils.AuditConstants;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ControlFamilyService {
    private final UserRepository userRepository;
    private final PolicyRepository policyRepository;
    private final ControlFamiliesRepository repository;
    private final AuditService auditService;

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

        // Capture old values
        String oldName = entity.getName();
        String oldDescription = entity.getDescription();
        String oldStatus = entity.getStatus().name();

        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        if (request.getStatus() != null) {
            entity.setStatus(ControlFamilies.Status.valueOf(request.getStatus()));
        }
        String email = SecurityUtils.getCurrentUserEmail();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        entity.setUpdatedBy(user);
        entity.setUpdatedAt(LocalDateTime.now());

        ControlFamilies updated = repository.save(entity);
        auditService.log(
                AuditConstants.ENTITY_CONTROL_FAMILY,
                entity.getControlFamilyId(),
                AuditConstants.ACTION_UPDATE,
                request.getReason(),
                user.getUserId(),

                oldName,
                entity.getName(),

                oldDescription,
                entity.getDescription(),

                oldStatus,
                entity.getStatus().name()
        );
        return mapToResponse(updated);
    }

    @Transactional
    public ControlFamilyResponse toggleStatus(Long id) {

        ControlFamilies entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Control family not found"));

        String oldStatus = entity.getStatus().name();

        if(entity.getStatus() == ControlFamilies.Status.ACTIVE)
            entity.setStatus(ControlFamilies.Status.INACTIVE);
        else
            entity.setStatus(ControlFamilies.Status.ACTIVE);

        String email = SecurityUtils.getCurrentUserEmail();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        entity.setUpdatedBy(user);
        repository.save(entity);

        auditService.log(
                AuditConstants.ENTITY_CONTROL_FAMILY,
                id,
                AuditConstants.ACTION_STATUS_CHANGE,
                "Status toggled",
                user.getUserId(),

                entity.getName(),
                entity.getName(),

                entity.getDescription(),
                entity.getDescription(),

                oldStatus,
                entity.getStatus().name()
        );

        return mapToResponse(entity);
    }

    @Transactional
    public void delete(Long id, String reason) {

        ControlFamilies entity = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Control family not found"));

        if (!entity.getControls().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Cannot delete family with assigned controls");
        }

        String oldName = entity.getName();
        String oldDescription = entity.getDescription();
        String oldStatus = entity.getStatus().name();

        String email = SecurityUtils.getCurrentUserEmail();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        repository.delete(entity);

        auditService.log(
                AuditConstants.ENTITY_CONTROL_FAMILY,
                id,
                AuditConstants.ACTION_DELETE,
                reason,
                user.getUserId(),

                oldName,
                null,

                oldDescription,
                null,

                oldStatus,
                null
        );
    }
    @Transactional(readOnly = true)
    public List<ControlFamilyResponse> listAll() {
        List<ControlFamilies> entities = repository.findAllWithAssociations();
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
                .mappedControlCount(
                        (int) repository.countControlsByFamilyId(entity.getControlFamilyId())
                )
                .build();
    }
}