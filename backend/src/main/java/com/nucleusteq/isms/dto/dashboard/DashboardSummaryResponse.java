package com.nucleusteq.isms.dto.dashboard;

import java.util.List;

public record DashboardSummaryResponse(
        Metrics metrics,
        List<FamilyDistribution> familyDistribution,
        List<String> warnings
) {
    public record Metrics(
            long totalControls,
            long activeControls,
            long inactiveControls,
            long totalFamilies,
            long totalTscs,
            long totalPolicies,
            long evidenceCompleted
    ) {
    }

    public record FamilyDistribution(
            Long id,
            String title,
            long count,
            int percentage
    ) {
    }
}
