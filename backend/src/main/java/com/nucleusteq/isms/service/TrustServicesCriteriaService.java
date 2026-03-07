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
import com.nucleusteq.isms.config.CacheConfig;
import com.nucleusteq.isms.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TrustServicesCriteriaService {
    private final PolicyRepository policyRepository;
    private final UserRepository userRepository;
    private final TrustServicesCriteriaRepository repository;

    @CacheEvict(cacheNames = { CacheConfig.CACHE_CRITERIA, CacheConfig.CACHE_CRITERION }, allEntries = true)
    public TrustServicesCriteriaResponse create(
            TrustServicesCriteriaRequest request,
            Long userId
    ) {
        Policy policy = policyRepository.findById(request.getPolicyId())
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));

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

        return mapToResponse(entity);
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheConfig.CACHE_CRITERIA, key = "'policy-' + (#policyId != null ? #policyId : 'all')")
    public List<TrustServicesCriteriaResponse> getAll(Long policyId) {
        List<TrustServicesCriteria> list = policyId != null
                ? repository.findByPolicyIdWithAssociations(policyId)
                : repository.findAllWithAssociations();
        return list.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheConfig.CACHE_CRITERION, key = "#id")
    public TrustServicesCriteriaResponse getById(Long id) {
        TrustServicesCriteria entity = repository.findByIdWithAssociations(id)
                .orElseThrow(() -> new ResourceNotFoundException("TSC not found"));
        return mapToResponse(entity);
    }

    @CacheEvict(cacheNames = { CacheConfig.CACHE_CRITERIA, CacheConfig.CACHE_CRITERION }, allEntries = true)
    public TrustServicesCriteriaResponse update(
            Long id,
            TrustServicesCriteriaRequest request,
            Long userId
    ) {

        TrustServicesCriteria entity =
                repository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException("TSC not found"));

        Policy policy = policyRepository.findById(request.getPolicyId())
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        entity.setPolicy(policy);
        entity.setUpdatedBy(user);

        repository.save(entity);

        return mapToResponse(entity);
    }

    @CacheEvict(cacheNames = { CacheConfig.CACHE_CRITERIA, CacheConfig.CACHE_CRITERION }, allEntries = true)
    public void delete(Long id) {
        TrustServicesCriteria entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Control family not found"));

        if (!entity.getControls().isEmpty()) {
            throw new IllegalStateException("Cannot delete mapped TSC");
        }
        repository.deleteById(id);
    }

    @CacheEvict(cacheNames = { CacheConfig.CACHE_CRITERIA, CacheConfig.CACHE_CRITERION }, allEntries = true)
    public TrustServicesCriteriaResponse toggleStatus(
            Long id,
            Long userId
    ) {

        TrustServicesCriteria entity =
                repository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException("TSC not found"));

        if (entity.getStatus() == StatusEnum.ACTIVE)
            entity.setStatus(StatusEnum.INACTIVE);
        else
            entity.setStatus(StatusEnum.ACTIVE);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        entity.setUpdatedBy(user);

        repository.save(entity);

        return mapToResponse(entity);
    }

    private TrustServicesCriteriaResponse mapToResponse(
            TrustServicesCriteria entity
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
                .build();
    }
}