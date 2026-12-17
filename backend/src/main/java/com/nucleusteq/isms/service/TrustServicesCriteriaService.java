package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.TrustServicesCriteriaRequest;
import com.nucleusteq.isms.dto.TrustServicesCriteriaResponse;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Policy;
import com.nucleusteq.isms.model.TrustServicesCriteria.StatusEnum;
import com.nucleusteq.isms.model.TrustServicesCriteria;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.PolicyRepository;
import com.nucleusteq.isms.repository.TrustServicesCriteriaRepository;
import com.nucleusteq.isms.repository.ControlRepository;
import com.nucleusteq.isms.config.CacheConfig;
import com.nucleusteq.isms.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.nucleusteq.isms.utils.AuditConstants;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import com.nucleusteq.isms.service.AuditService;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TrustServicesCriteriaService {
    private final PolicyRepository policyRepository;
    private final UserRepository userRepository;
    private final TrustServicesCriteriaRepository repository;
    private final AuditService auditService;
    private final ControlRepository controlRepository;
    private final OrganizationCatalogScopeService catalogScope;

    @CacheEvict(cacheNames = { CacheConfig.CACHE_CRITERIA, CacheConfig.CACHE_CRITERION }, allEntries = true)
    @Transactional
    public TrustServicesCriteriaResponse create(
            TrustServicesCriteriaRequest request,
            Long userId
    ) {
        catalogScope.requireCanCreateCustomRecord();
        Policy policy = policyRepository.findById(request.getPolicyId())
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));
        if (!catalogScope.isPortalAdmin()) {
            catalogScope.requireCanUsePolicyForCustomControl(policy);
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        TrustServicesCriteria entity = new TrustServicesCriteria();

        entity.setPolicy(policy);
        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        entity.setStatus(StatusEnum.ACTIVE);
        entity.setCreatedBy(user);
        entity.setUpdatedBy(user);

        repository.save(entity);
        auditService.record(
                AuditConstants.ENTITY_TSC,
                entity.getTrustServicesCriteriaId(),
                catalogScope.currentOrganizationId(),
                AuditConstants.ACTION_CREATE,
                null,
                null,
                AuditService.values(
                        "name", entity.getName(),
                        "description", entity.getDescription(),
                        "policyId", policy.getPolicyId(),
                        "status", entity.getStatus().name()
                )
        );

        return mapToResponse(entity);
    }

    @Transactional(readOnly = true)
    public List<TrustServicesCriteriaResponse> getAll(Long policyId) {
        List<TrustServicesCriteria> list = catalogScope.visibleCriteria().stream()
                .filter(criteria -> policyId == null || (criteria.getPolicy() != null
                        && policyId.equals(criteria.getPolicy().getPolicyId())))
                .toList();
        List<com.nucleusteq.isms.model.Control> visibleControls =
                catalogScope.visibleControls();
        return list.stream()
                .map(criteria -> mapToResponse(criteria, visibleControls.stream()
                        .filter(control -> control.getTrustServicesCriteria() != null
                                && criteria.getTrustServicesCriteriaId().equals(
                                        control.getTrustServicesCriteria()
                                                .getTrustServicesCriteriaId()))
                        .count()))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public TrustServicesCriteriaResponse getById(Long id) {
        TrustServicesCriteria entity = repository.findByIdWithAssociations(id)
                .orElseThrow(() -> new ResourceNotFoundException("TSC not found"));
        if (!catalogScope.canViewCriteria(entity)) {
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "You cannot access this trust services criterion");
        }
        return mapToResponse(entity);
    }

    @CacheEvict(cacheNames = { CacheConfig.CACHE_CRITERIA, CacheConfig.CACHE_CRITERION }, allEntries = true)
    @Transactional
    public TrustServicesCriteriaResponse update(
            Long id,
            TrustServicesCriteriaRequest request,
            Long userId
    ) {
        TrustServicesCriteria entity =
                repository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException("TSC not found"));
        catalogScope.requireManageCriteria(entity);

        Policy policy = policyRepository.findById(request.getPolicyId())
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));
        if (!catalogScope.isPortalAdmin()) {
            catalogScope.requireManagePolicy(policy);
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Long oldPolicyId = entity.getPolicy() != null
                ? entity.getPolicy().getPolicyId()
                : null;
        // Capture all old values
        String oldName = entity.getName();
        String oldDescription = entity.getDescription();
        String oldStatus = entity.getStatus().name();

        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        entity.setPolicy(policy);
        entity.setUpdatedBy(user);
        if (request.getStatus() != null) {
            entity.setStatus(StatusEnum.valueOf(request.getStatus()));
        }
        repository.save(entity);

        auditService.record(
                AuditConstants.ENTITY_TSC,
                entity.getTrustServicesCriteriaId(),
                catalogScope.currentOrganizationId(),
                AuditConstants.ACTION_UPDATE,
                request.getReason(),
                AuditService.values(
                        "name", oldName,
                        "description", oldDescription,
                        "status", oldStatus,
                        "policyId", oldPolicyId
                ),
                AuditService.values(
                        "name", entity.getName(),
                        "description", entity.getDescription(),
                        "status", entity.getStatus().name(),
                        "policyId", policy.getPolicyId()
                )
        );

        return mapToResponse(entity);
    }

    @Transactional
    @CacheEvict(cacheNames = { CacheConfig.CACHE_CRITERIA, CacheConfig.CACHE_CRITERION }, allEntries = true)
    public void delete(Long id, String reason, Long userId) {
        TrustServicesCriteria existing = repository.findByIdWithAssociations(id)
                .orElseThrow(() -> new ResourceNotFoundException("TSC not found"));
        catalogScope.requireManageCriteria(existing);
        if (controlRepository.existsByTrustServicesCriteria_TrustServicesCriteriaId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Cannot delete mapped TSC");
        }

        TrustServicesCriteria entity = existing;

        // Capture oldd values
        String oldName = entity.getName();
        String oldDescription = entity.getDescription();
        String oldStatus = entity.getStatus().name();

        repository.deleteById(id);
        auditService.log(
                AuditConstants.ENTITY_TSC,
                id,
                AuditConstants.ACTION_DELETE,
                reason,
                userId,

                oldName,
                null,

                oldDescription,
                null,

                oldStatus,
                null
        );
    }

    @CacheEvict(cacheNames = { CacheConfig.CACHE_CRITERIA, CacheConfig.CACHE_CRITERION }, allEntries = true)
    @Transactional
    public TrustServicesCriteriaResponse toggleStatus(
            Long id,
            Long userId
    ) {
        TrustServicesCriteria entity =
                repository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException("TSC not found"));
        catalogScope.requireManageCriteria(entity);

        String oldStatus = entity.getStatus().name();

        if (entity.getStatus() == StatusEnum.ACTIVE)
            entity.setStatus(StatusEnum.INACTIVE);
        else
            entity.setStatus(StatusEnum.ACTIVE);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        entity.setUpdatedBy(user);

        repository.save(entity);

        auditService.log(
                AuditConstants.ENTITY_TSC,
                id,
                AuditConstants.ACTION_STATUS_CHANGE,
                "Status toggled",
                userId,

                entity.getName(),
                entity.getName(),

                entity.getDescription(),
                entity.getDescription(),

                oldStatus,
                entity.getStatus().name()
        );
        return mapToResponse(entity);
    }

    private TrustServicesCriteriaResponse mapToResponse(
            TrustServicesCriteria entity
    ) {
        long mappedCount = catalogScope.visibleControls().stream()
                .filter(control -> control.getTrustServicesCriteria() != null
                        && entity.getTrustServicesCriteriaId().equals(
                                control.getTrustServicesCriteria()
                                        .getTrustServicesCriteriaId()))
                .count();
        return mapToResponse(entity, mappedCount);
    }

    private TrustServicesCriteriaResponse mapToResponse(
            TrustServicesCriteria entity,
            long mappedCount
    ) {
        return TrustServicesCriteriaResponse.builder()
                .id(entity.getTrustServicesCriteriaId())
                .policyId(entity.getPolicy().getPolicyId())
                .name(entity.getName())
                .description(entity.getDescription())
                .status(entity.getStatus())
                .createdBy(entity.getCreatedBy().getUserId())
                .updatedBy(entity.getUpdatedBy().getUserId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .mappedControlCount(mappedCount)
                .build();
    }
}