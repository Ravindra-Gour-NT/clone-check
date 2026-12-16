package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.dashboard.DashboardSummaryResponse;
import com.nucleusteq.isms.repository.DashboardCatalogProjection;
import com.nucleusteq.isms.repository.DashboardControlProjection;
import com.nucleusteq.isms.repository.ControlEvidenceRepository;
import com.nucleusteq.isms.repository.ProjectControlEvidenceFileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DashboardStatisticsServiceTest {

    @Mock
    private OrganizationCatalogScopeService catalogScope;

    @Mock
    private ControlEvidenceRepository controlEvidenceRepository;

    @Mock
    private ProjectControlEvidenceFileRepository projectControlEvidenceFileRepository;

    @InjectMocks
    private DashboardStatisticsService dashboardStatisticsService;

    @Test
    void summaryAggregatesMetricsDistributionWarningsAndEvidenceInBulk() {
        DashboardControlProjection activeControl =
                control(1L, "C-1", true, null, 10L, 20L);
        DashboardControlProjection inactiveControl =
                control(2L, "C-2", false, 30L, 10L, null);
        DashboardCatalogProjection family = catalogItem(10L, "Security");
        DashboardCatalogProjection mappedCriteria = catalogItem(20L, "Security");
        DashboardCatalogProjection emptyCriteria = catalogItem(21L, "Availability");
        when(catalogScope.visibleDashboardCatalog()).thenReturn(new VisibleDashboardCatalog(
                List.of(activeControl, inactiveControl),
                1L,
                List.of(mappedCriteria, emptyCriteria),
                List.of(family)
        ));
        when(catalogScope.isOrganizationAdmin()).thenReturn(false);
        when(controlEvidenceRepository.countAndAttachmentByControlIdIn(List.of(1L, 2L)))
                .thenReturn(List.of(
                        new Object[]{1L, 2L, 2L},
                        new Object[]{2L, 1L, 0L}
                ));

        DashboardSummaryResponse summary = dashboardStatisticsService.getSummary();

        assertEquals(new DashboardSummaryResponse.Metrics(2, 1, 1, 1, 2, 1, 1),
                summary.metrics());
        assertEquals(List.of(new DashboardSummaryResponse.FamilyDistribution(
                10L, "Security", 2, 100)), summary.familyDistribution());
        assertEquals(List.of(
                "1 Active Control have no mapped Policy",
                "TSC \"Availability\" has no Active Controls"
        ), summary.warnings());
        verify(controlEvidenceRepository).countAndAttachmentByControlIdIn(List.of(1L, 2L));
        verify(projectControlEvidenceFileRepository, never())
                .countDistinctEvidencePointsWithFilesByControlCode(anyLong(), anyCollection());
        verify(projectControlEvidenceFileRepository, never())
                .countDistinctEvidencePointsWithFiles(anyLong(), anyString());
    }

    @Test
    void organizationEvidenceCountsAreLoadedWithOneGroupedQuery() {
        DashboardControlProjection control = control(4L, "C-4", true, null, null, null);
        when(catalogScope.visibleDashboardCatalog()).thenReturn(new VisibleDashboardCatalog(
                List.of(control), 0L, List.of(), List.of()));
        when(catalogScope.isOrganizationAdmin()).thenReturn(true);
        when(catalogScope.isPortalAdmin()).thenReturn(false);
        when(catalogScope.currentOrganizationId()).thenReturn(7L);
        when(controlEvidenceRepository.countAndAttachmentByControlIdIn(List.of(4L)))
                .thenReturn(List.<Object[]>of(new Object[]{4L, 2L, 0L}));
        when(projectControlEvidenceFileRepository
                .countDistinctEvidencePointsWithFilesByControlCode(7L, java.util.Set.of("C-4")))
                .thenReturn(List.<Object[]>of(new Object[]{"C-4", 2L}));

        DashboardSummaryResponse summary = dashboardStatisticsService.getSummary();

        assertEquals(1, summary.metrics().evidenceCompleted());
        verify(projectControlEvidenceFileRepository)
                .countDistinctEvidencePointsWithFilesByControlCode(7L, java.util.Set.of("C-4"));
        verify(projectControlEvidenceFileRepository, never())
                .countDistinctEvidencePointsWithFiles(anyLong(), anyString());
    }

    @Test
    void emptyVisibleCatalogReturnsZeroStatisticsWithoutEvidenceQueries() {
        when(catalogScope.visibleDashboardCatalog()).thenReturn(
                new VisibleDashboardCatalog(List.of(), 0L, List.of(), List.of()));
        when(catalogScope.isOrganizationAdmin()).thenReturn(false);

        DashboardSummaryResponse summary = dashboardStatisticsService.getSummary();

        assertEquals(new DashboardSummaryResponse.Metrics(0, 0, 0, 0, 0, 0, 0),
                summary.metrics());
        assertEquals(List.of(), summary.familyDistribution());
        assertEquals(List.of(), summary.warnings());
        verifyNoInteractions(controlEvidenceRepository, projectControlEvidenceFileRepository);
    }

    private DashboardControlProjection control(
            Long id,
            String code,
            boolean active,
            Long policyId,
            Long familyId,
            Long criteriaId
    ) {
        return new DashboardControlProjection() {
            public Long getControlId() { return id; }
            public String getControlCode() { return code; }
            public Boolean getIsActive() { return active; }
            public Long getPolicyId() { return policyId; }
            public Long getFamilyId() { return familyId; }
            public Long getCriteriaId() { return criteriaId; }
        };
    }

    private DashboardCatalogProjection catalogItem(Long id, String name) {
        return new DashboardCatalogProjection() {
            public Long getId() { return id; }
            public String getName() { return name; }
            public Long getCreatedByUserId() { return null; }
        };
    }
}
