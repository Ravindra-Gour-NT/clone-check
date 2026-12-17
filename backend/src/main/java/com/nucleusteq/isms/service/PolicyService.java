package com.nucleusteq.isms.service;

import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Policy;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.repository.PolicyRepository;
import com.nucleusteq.isms.config.CacheConfig;
import com.nucleusteq.isms.utils.AuditConstants;
import com.nucleusteq.isms.utils.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class PolicyService {

    @Autowired
    private PolicyRepository repo;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuditService auditService;

    @Autowired
    private OrganizationCatalogScopeService catalogScope;

    @Transactional(readOnly = true)
    //@Cacheable(cacheNames = CacheConfig.CACHE_POLICIES, key = "'all'")
    public List<Policy> getAll() {
        List<Policy> policies = catalogScope.visiblePolicies();
        Map<Long, Long> visibleControlCounts = catalogScope.visibleControls().stream()
                .filter(control -> control.getPolicy() != null)
                .collect(Collectors.groupingBy(
                        control -> control.getPolicy().getPolicyId(),
                        Collectors.counting()));
        policies.forEach(policy -> policy.setMappedControlCount(
                visibleControlCounts.getOrDefault(policy.getPolicyId(), 0L).intValue()));

        return policies;
    }

    @Transactional(readOnly = true)
    public Policy getById(Long id) {
        Policy policy = repo.findByIdWithAssociations(id)
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));
        if (!catalogScope.canViewPolicy(policy)) {
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "You cannot access this policy");
        }
        return policy;
    }

    @CacheEvict(cacheNames = { CacheConfig.CACHE_POLICIES, CacheConfig.CACHE_POLICY }, allEntries = true)
    @Transactional
    public Policy create(Policy policy) {
        catalogScope.requireCanCreateCustomRecord();
        if(repo.findByNameAndVersion(policy.getName(), policy.getVersion()).isPresent())
            throw new RuntimeException("Policy already exists");

        String email = SecurityUtils.getCurrentUserEmail();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        policy.setCreatedBy(user);
        policy.setUpdatedBy(user);
        policy.setFilePath(null);
        if (catalogScope.isPortalAdmin()) {
            policy.setOrganization(null);
        } else {
            Organization organization = user.getOrganization();
            if (organization == null
                    || !organization.getId().equals(catalogScope.currentOrganizationId())) {
                throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                        "A valid organization is required to create a custom policy");
            }
            policy.setOrganization(organization);
        }
        Policy created = repo.save(policy);
        auditService.record(
                AuditConstants.ENTITY_POLICY,
                created.getPolicyId(),
                created.getOrganization() != null ? created.getOrganization().getId() : null,
                AuditConstants.ACTION_CREATE,
                null,
                null,
                AuditService.values(
                        "name", created.getName(),
                        "version", created.getVersion(),
                        "status", created.getStatus() != null ? created.getStatus().name() : null,
                        "organizationId", created.getOrganization() != null
                                ? created.getOrganization().getId()
                                : null
                )
        );
        return created;
    }

    @Transactional
    @CacheEvict(cacheNames = { CacheConfig.CACHE_POLICIES, CacheConfig.CACHE_POLICY }, allEntries = true)
    public Policy update(Long id, Policy req) {

        Policy policy = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));
        catalogScope.requireManagePolicy(policy);

        String email = SecurityUtils.getCurrentUserEmail();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String oldName = policy.getName();
        String oldVersion = policy.getVersion();
        String oldDescription = policy.getDescription();
        String oldStatus = policy.getStatus() != null ? policy.getStatus().name() : null;
        if (req.getName() != null)
            policy.setName(req.getName());

        if (req.getVersion() != null)
            policy.setVersion(req.getVersion());

        if (req.getDescription() != null)
            policy.setDescription(req.getDescription());

        if (req.getStatus() != null)
            policy.setStatus(req.getStatus());

        policy.setUpdatedBy(user);
        Policy updated = repo.save(policy);
        auditService.record(
                AuditConstants.ENTITY_POLICY,
                updated.getPolicyId(),
                updated.getOrganization() != null ? updated.getOrganization().getId() : null,
                AuditConstants.ACTION_UPDATE,
                null,
                AuditService.values(
                        "name", oldName,
                        "version", oldVersion,
                        "description", oldDescription,
                        "status", oldStatus
                ),
                AuditService.values(
                        "name", updated.getName(),
                        "version", updated.getVersion(),
                        "description", updated.getDescription(),
                        "status", updated.getStatus() != null ? updated.getStatus().name() : null
                )
        );
        return updated;
    }

    @Transactional
    @CacheEvict(cacheNames = { CacheConfig.CACHE_POLICIES, CacheConfig.CACHE_POLICY }, allEntries = true)
    public Policy updateFilePath(Long id, String filePath) {
        Policy policy = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));
        catalogScope.requireManagePolicy(policy);
        String oldFilePath = policy.getFilePath();
        policy.setFilePath(filePath);
        String email = SecurityUtils.getCurrentUserEmail();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        policy.setUpdatedBy(user);
        Policy updated = repo.save(policy);
        auditService.record(
                AuditConstants.ENTITY_POLICY,
                updated.getPolicyId(),
                updated.getOrganization() != null ? updated.getOrganization().getId() : null,
                AuditConstants.ACTION_UPDATE,
                "Policy file updated",
                AuditService.values("filePath", oldFilePath),
                AuditService.values("filePath", filePath)
        );
        return updated;
    }

    public void requireManagePolicy(Long id) {
        Policy policy = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));
        catalogScope.requireManagePolicy(policy);
    }

    @CacheEvict(cacheNames = { CacheConfig.CACHE_POLICIES, CacheConfig.CACHE_POLICY }, allEntries = true)
    @Transactional
    public void delete(Long id, String reason) {
        Policy policy = repo.findByIdWithAssociations(id)
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));
        catalogScope.requireManagePolicy(policy);

        String oldName = policy.getName();
        String oldDescription = policy.getDescription();
        String oldStatus = policy.getStatus() != null ? policy.getStatus().name() : null;

        String email = SecurityUtils.getCurrentUserEmail();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Long userId = user.getUserId();

        try {
            repo.delete(policy);
        } catch (DataIntegrityViolationException ex) {
            // Database still has references to this policy (e.g., mapped controls/control families)
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Policy cannot be deleted because it is mapped to one or more controls or control families."
            );
        }

        auditService.record(
                AuditConstants.ENTITY_POLICY,
                id,
                policy.getOrganization() != null ? policy.getOrganization().getId() : null,
                AuditConstants.ACTION_DELETE,
                reason != null ? reason : "",
                AuditService.values(
                        "name", oldName,
                        "description", oldDescription,
                        "status", oldStatus
                ),
                null
        );
    }
}