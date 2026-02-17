package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.TrustServicesCriteriaRequest;
import com.nucleusteq.isms.dto.TrustServicesCriteriaResponse;
import com.nucleusteq.isms.enums.StatusEnum;
import com.nucleusteq.isms.model.TrustServicesCriteria;
import com.nucleusteq.isms.repository.TrustServicesCriteriaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TrustServicesCriteriaService {

    private final TrustServicesCriteriaRepository repository;

    public TrustServicesCriteriaResponse create(
            TrustServicesCriteriaRequest request,
            Long userId
    ) {

        TrustServicesCriteria entity =
                TrustServicesCriteria.builder()
                        .policyId(request.getPolicyId())
                        .name(request.getName())
                        .description(request.getDescription())
                        .status(StatusEnum.ACTIVE)
                        .createdBy(userId)
                        .updatedBy(userId)
                        .createdAt(Instant.now())
                        .updatedAt(Instant.now())
                        .build();

        repository.save(entity);

        return mapToResponse(entity);
    }

    public List<TrustServicesCriteriaResponse> getAll(Long policyId) {

        List<TrustServicesCriteria> list;

        if (policyId != null) {
            list = repository.findByPolicyId(policyId);
        } else {
            list = repository.findAll();
        }

        return list.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public TrustServicesCriteriaResponse getById(Long id) {

        TrustServicesCriteria entity =
                repository.findById(id)
                        .orElseThrow(() ->
                                new RuntimeException("TSC not found"));

        return mapToResponse(entity);
    }

    public TrustServicesCriteriaResponse update(
            Long id,
            TrustServicesCriteriaRequest request,
            Long userId
    ) {

        TrustServicesCriteria entity =
                repository.findById(id)
                        .orElseThrow(() ->
                                new RuntimeException("TSC not found"));

        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        entity.setPolicyId(request.getPolicyId());
        entity.setUpdatedBy(userId);
        entity.setUpdatedAt(Instant.now());

        repository.save(entity);

        return mapToResponse(entity);
    }

    public void delete(Long id) {

        repository.deleteById(id);
    }

    public TrustServicesCriteriaResponse toggleStatus(
            Long id,
            Long userId
    ) {

        TrustServicesCriteria entity =
                repository.findById(id)
                        .orElseThrow(() ->
                                new RuntimeException("TSC not found"));

        if (entity.getStatus() == StatusEnum.ACTIVE)
            entity.setStatus(StatusEnum.INACTIVE);
        else
            entity.setStatus(StatusEnum.ACTIVE);

        entity.setUpdatedBy(userId);
        entity.setUpdatedAt(Instant.now());

        repository.save(entity);

        return mapToResponse(entity);
    }

    private TrustServicesCriteriaResponse mapToResponse(
            TrustServicesCriteria entity
    ) {

        return TrustServicesCriteriaResponse.builder()
                .id(entity.getId())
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