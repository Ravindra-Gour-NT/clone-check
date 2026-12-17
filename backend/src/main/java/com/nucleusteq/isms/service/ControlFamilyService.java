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
    private final AuditService auditService;
    private final OrganizationCatalogScopeService catalogScope;

    @Transactional
    public ControlFamilyResponse create(ControlFamilyRequest request){
        catalogScope.requireCanCreateCustomRecord();
        if(repository.existsByPolicyPolicyIdAndName(request.getPolicyId(), request.getName())) {
            throw new IllegalArgumentException(("Control family exists with this name and policyId"));
        }

        Policy policy = policyRepository.findById(request.getPolicyId())
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));
        if (!catalogScope.isPortalAdmin()) {
            catalogScope.requireCanUsePolicyForCustomControl(policy);
        }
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
        auditService.record(
                AuditConstants.ENTITY_CONTROL_FAMILY,
                saved.getControlFamilyId(),
                catalogScope.currentOrganizationId(),
                AuditConstants.ACTION_CREATE,
                null,
                null,
                AuditService.values(
                        "name", saved.getName(),
                        "description", saved.getDescription(),
                        "policyId", policy.getPolicyId()
                )
        );

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public ControlFamilyResponse getById(Long id) {
        ControlFamilies entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Control family not found"));
        if (!catalogScope.canViewFamily(entity)) {
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "You cannot access this control family");
        }
        return mapToResponse(entity);
    }

    @Transactional
    public ControlFamilyResponse update(Long id, ControlFamilyRequest request) {
        ControlFamilies entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Control family now found"));
        catalogScope.requireManageFamily(entity);
        Policy policy = policyRepository.findById(request.getPolicyId())
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));
        if (!catalogScope.isPortalAdmin()) {
            catalogScope.requireManagePolicy(policy);
        }
        if (entity.getPolicy() == null
                || !entity.getPolicy().getPolicyId().equals(policy.getPolicyId())) {
            throw new IllegalArgumentException("A control family cannot be moved to another policy");
        }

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
        catalogScope.requireManageFamily(entity);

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
        catalogScope.requireManageFamily(entity);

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
        List<ControlFamilies> entities = catalogScope.visibleFamilies();
        List<com.nucleusteq.isms.model.Control> visibleControls =
                catalogScope.visibleControls();
        return entities.stream()
                .map(entity -> mapToResponse(entity, visibleControls.stream()
                        .filter(control -> control.getControlFamilies() != null
                                && entity.getControlFamilyId().equals(
                                        control.getControlFamilies().getControlFamilyId()))
                        .count()))
                .collect(Collectors.toList());
    }

    private ControlFamilyResponse mapToResponse(ControlFamilies entity){
        long visibleControlCount = catalogScope.visibleControls().stream()
                .filter(control -> control.getControlFamilies() != null
                        && entity.getControlFamilyId().equals(
                                control.getControlFamilies().getControlFamilyId()))
                .count();
        return mapToResponse(entity, visibleControlCount);
    }

    private ControlFamilyResponse mapToResponse(ControlFamilies entity, long visibleControlCount){
        return ControlFamilyResponse.builder()
                .controlFamilyId(entity.getControlFamilyId())
                .policyId(entity.getPolicy() != null ? entity.getPolicy().getPolicyId() : null)
                .name(entity.getName())
                .description(entity.getDescription())
                .createdBy(entity.getCreatedBy().getUserId())
                .status(entity.getStatus().name())
                .createdAt(entity.getCreatedAt())
                .updatedBy(entity.getUpdatedBy().getUserId())
                .updatedAt(entity.getUpdatedAt())
                .mappedControlCount((int) visibleControlCount)
                .build();
    }
}