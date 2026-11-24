package com.nucleusteq.isms.dto;

public record OrganizationSummaryCountsResponse(
        long total,
        long active,
        long inactive
) {
}
