package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.ApiResponse;
import com.nucleusteq.isms.dto.dashboard.DashboardSearchResponse;
import com.nucleusteq.isms.dto.dashboard.DashboardSummaryResponse;
import com.nucleusteq.isms.service.DashboardStatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@PreAuthorize("hasAnyRole('ORG_ADMIN', 'PORTAL_ADMIN', 'DEPT_HEAD')")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardStatisticsService dashboardStatisticsService;

    @GetMapping("/summary")
    public ApiResponse<DashboardSummaryResponse> getSummary() {
        return ApiResponse.success(
                "Dashboard summary fetched successfully",
                dashboardStatisticsService.getSummary()
        );
    }

    @GetMapping("/search")
    public ApiResponse<DashboardSearchResponse> search(@RequestParam String query) {
        return ApiResponse.success(
                "Dashboard search completed",
                dashboardStatisticsService.search(query)
        );
    }
}
