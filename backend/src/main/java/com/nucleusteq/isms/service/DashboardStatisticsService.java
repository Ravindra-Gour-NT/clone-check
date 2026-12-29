package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.dashboard.DashboardSearchResponse;
import com.nucleusteq.isms.dto.dashboard.DashboardSummaryResponse;
import com.nucleusteq.isms.model.Control;
import com.nucleusteq.isms.model.Policy;
import com.nucleusteq.isms.repository.DashboardCatalogProjection;
import com.nucleusteq.isms.repository.DashboardControlProjection;
import com.nucleusteq.isms.repository.ControlEvidenceRepository;
import com.nucleusteq.isms.repository.EvidenceRepository;
import com.nucleusteq.isms.repository.ProjectControlEvidenceFileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class DashboardStatisticsService {

    private final OrganizationCatalogScopeService catalogScope;
    private final ControlEvidenceRepository controlEvidenceRepository;
    private final ProjectControlEvidenceFileRepository projectControlEvidenceFileRepository;
    private final EvidenceRepository evidenceRepository;

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary() {
        long startedAt = System.nanoTime();
        VisibleDashboardCatalog catalog = catalogScope.visibleDashboardCatalog();
        long scopeLoadedAt = System.nanoTime();
        List<DashboardControlProjection> controls = catalog.controls();
        Map<Long, EvidenceCounts> evidenceCounts = loadEvidenceCounts(controls);
        Map<String, Long> organizationEvidenceCounts = loadOrganizationEvidenceCounts(controls);
        long evidenceLoadedAt = System.nanoTime();
        boolean useOrgEvidenceCounts = !catalogScope.isPortalAdmin()
                && (catalogScope.isOrganizationAdmin() || catalogScope.isDepartmentHead());

        long activeControls = 0;
        long activeWithoutPolicy = 0;
        long evidenceCompleted = 0;
        Set<Long> tscsWithActiveControls = new HashSet<>();
        Map<Long, Long> controlsByFamily = new HashMap<>();
        for (DashboardControlProjection control : controls) {
            if (control.getFamilyId() != null) {
                controlsByFamily.merge(control.getFamilyId(), 1L, Long::sum);
            }

            EvidenceCounts counts = evidenceCounts.get(control.getControlId());
            long total = counts == null ? 0 : counts.total();
            long attached = useOrgEvidenceCounts
                    ? organizationEvidenceCounts.getOrDefault(control.getControlCode(), 0L)
                    : counts == null ? 0 : counts.withFile();
            if (total > 0 && attached == total) {
                evidenceCompleted++;
            }

            if (Boolean.FALSE.equals(control.getIsActive())) {
                continue;
            }

            activeControls++;
            if (control.getPolicyId() == null) {
                activeWithoutPolicy++;
            }
            if (control.getCriteriaId() != null) {
                tscsWithActiveControls.add(control.getCriteriaId());
            }
        }

        Map<Long, DashboardCatalogProjection> familyById = new LinkedHashMap<>();
        catalog.families().forEach(family -> familyById.put(family.getId(), family));
        long totalControls = controls.size();
        List<DashboardSummaryResponse.FamilyDistribution> familyDistribution =
                buildFamilyDistribution(controlsByFamily, familyById, totalControls);
        List<String> warnings = buildWarnings(
                activeWithoutPolicy, catalog.criteria(), tscsWithActiveControls);
        DashboardSummaryResponse.Metrics metrics = new DashboardSummaryResponse.Metrics(
                totalControls,
                activeControls,
                totalControls - activeControls,
                catalog.families().size(),
                catalog.criteria().size(),
                catalog.policyCount(),
                evidenceCompleted
        );

        DashboardSummaryResponse summary =
                new DashboardSummaryResponse(metrics, familyDistribution, warnings);
        long finishedAt = System.nanoTime();
        log.info(
                "Dashboard summary timings: scope={}ms evidence={}ms aggregation={}ms total={}ms",
                elapsedMillis(startedAt, scopeLoadedAt),
                elapsedMillis(scopeLoadedAt, evidenceLoadedAt),
                elapsedMillis(evidenceLoadedAt, finishedAt),
                elapsedMillis(startedAt, finishedAt)
        );
        return summary;
    }

    @Transactional(readOnly = true)
    public DashboardSearchResponse search(String query) {
        String normalized = query == null ? "" : query.trim().toLowerCase(java.util.Locale.ROOT);
        if (normalized.isEmpty()) {
            return new DashboardSearchResponse(false, null);
        }

        for (Control control : catalogScope.visibleControls()) {
            if (String.valueOf(control.getControlId()).contains(normalized)
                    || (control.getControlCode() != null
                        && control.getControlCode().toLowerCase(java.util.Locale.ROOT).contains(normalized))) {
                return new DashboardSearchResponse(
                        true, "/isms/controls/" + control.getControlId());
            }
        }

        for (Policy policy : catalogScope.visiblePolicies()) {
            if ((policy.getName() != null
                    && policy.getName().toLowerCase(java.util.Locale.ROOT).contains(normalized))
                    || String.valueOf(policy.getPolicyId()).contains(normalized)) {
                return new DashboardSearchResponse(true, "/isms/policy-repository");
            }
        }
        return new DashboardSearchResponse(false, null);
    }

    private Map<Long, EvidenceCounts> loadEvidenceCounts(
            List<DashboardControlProjection> controls
    ) {
        List<Long> controlIds = controls.stream()
                .map(DashboardControlProjection::getControlId)
                .filter(Objects::nonNull)
                .toList();
        if (controlIds.isEmpty()) {
            return Map.of();
        }

        Map<Long, EvidenceCounts> counts = new HashMap<>();
        for (Object[] row : controlEvidenceRepository.countAndAttachmentByControlIdIn(controlIds)) {
            Long controlId = ((Number) row[0]).longValue();
            long total = ((Number) row[1]).longValue();
            long withFile = row[2] == null ? 0 : ((Number) row[2]).longValue();
            counts.put(controlId, new EvidenceCounts(total, withFile));
        }
        return counts;
    }

    private Map<String, Long> loadOrganizationEvidenceCounts(
            List<DashboardControlProjection> controls
    ) {
        if (catalogScope.isPortalAdmin()
                || (!catalogScope.isOrganizationAdmin() && !catalogScope.isDepartmentHead())) {
            return Map.of();
        }
        Collection<String> controlCodes = controls.stream()
                .map(DashboardControlProjection::getControlCode)
                .filter(Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());
        Long organizationId = catalogScope.currentOrganizationId();
        if (organizationId == null || controlCodes.isEmpty()) {
            return Map.of();
        }

        Map<String, Set<Long>> evidencePointsByControlCode = new HashMap<>();
        for (Object[] row : projectControlEvidenceFileRepository
                .findDistinctEvidencePointsWithFilesByControlCode(organizationId, controlCodes)) {
            evidencePointsByControlCode
                    .computeIfAbsent((String) row[0], ignored -> new HashSet<>())
                    .add(((Number) row[1]).longValue());
        }
        for (Object[] row : evidenceRepository
                .findDistinctSubmittedEvidencePointsByControlCode(organizationId, controlCodes)) {
            evidencePointsByControlCode
                    .computeIfAbsent((String) row[0], ignored -> new HashSet<>())
                    .add(((Number) row[1]).longValue());
        }

        Map<String, Long> counts = new HashMap<>();
        for (Map.Entry<String, Set<Long>> entry : evidencePointsByControlCode.entrySet()) {
            counts.put(entry.getKey(), (long) entry.getValue().size());
        }
        return counts;
    }

    private List<DashboardSummaryResponse.FamilyDistribution> buildFamilyDistribution(
            Map<Long, Long> counts,
            Map<Long, DashboardCatalogProjection> familyById,
            long totalControls
    ) {
        List<DashboardSummaryResponse.FamilyDistribution> distribution = new ArrayList<>();
        counts.entrySet().stream()
                .sorted(Map.Entry.<Long, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(6)
                .forEach(entry -> {
                    DashboardCatalogProjection family = familyById.get(entry.getKey());
                    distribution.add(new DashboardSummaryResponse.FamilyDistribution(
                            entry.getKey(),
                            family == null ? String.valueOf(entry.getKey()) : family.getName(),
                            entry.getValue(),
                            (int) Math.round(entry.getValue() * 100.0 / Math.max(totalControls, 1))
                    ));
                });
        return distribution;
    }

    private List<String> buildWarnings(
            long activeWithoutPolicy,
            List<DashboardCatalogProjection> criteria,
            Set<Long> tscsWithActiveControls
    ) {
        List<String> warnings = new ArrayList<>();
        if (activeWithoutPolicy > 0) {
            warnings.add(activeWithoutPolicy + " Active Control"
                    + (activeWithoutPolicy != 1 ? "s" : "") + " have no mapped Policy");
        }
        for (DashboardCatalogProjection tsc : criteria) {
            if (!tscsWithActiveControls.contains(tsc.getId())) {
                warnings.add("TSC \"" + tsc.getName() + "\" has no Active Controls");
            }
        }
        return warnings;
    }

    private record EvidenceCounts(long total, long withFile) {
    }

    private long elapsedMillis(long start, long end) {
        return (end - start) / 1_000_000;
    }
}
