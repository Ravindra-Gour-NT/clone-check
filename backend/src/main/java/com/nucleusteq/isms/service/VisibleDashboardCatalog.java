package com.nucleusteq.isms.service;

import com.nucleusteq.isms.repository.DashboardCatalogProjection;
import com.nucleusteq.isms.repository.DashboardControlProjection;

import java.util.List;

public record VisibleDashboardCatalog(
        List<DashboardControlProjection> controls,
        long policyCount,
        List<DashboardCatalogProjection> criteria,
        List<DashboardCatalogProjection> families
) {
}
