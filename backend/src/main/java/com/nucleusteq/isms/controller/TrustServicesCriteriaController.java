package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.ApiResponse;
import com.nucleusteq.isms.dto.TrustServicesCriteriaRequest;
import com.nucleusteq.isms.dto.TrustServicesCriteriaResponse;
import com.nucleusteq.isms.service.TrustServicesCriteriaService;
import com.nucleusteq.isms.utils.JwtTokenProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@PreAuthorize("hasAnyRole('ORG_ADMIN', 'PORTAL_ADMIN','DEPT_HEAD')")
@RequestMapping("/api/trust-services-criteria")
@RequiredArgsConstructor
public class TrustServicesCriteriaController {

    private final TrustServicesCriteriaService service;
    private final JwtTokenProvider tokenProvider;

    @PostMapping
    public ApiResponse<TrustServicesCriteriaResponse> create(
            @Valid @RequestBody TrustServicesCriteriaRequest request,
            HttpServletRequest httpRequest
    ) {
        Long userId =
                tokenProvider.getUserIdFromToken(
                        tokenProvider.getTokenFromRequest(httpRequest)
                );

        return ApiResponse.success(
                "Created successfully",
                service.create(request, userId)
        );
    }

    @GetMapping
    public ApiResponse<List<TrustServicesCriteriaResponse>> getAll(
            @RequestParam(required = false) Long policyId
    ) {
        return ApiResponse.success(
                "Fetched successfully",
                service.getAll(policyId)
        );
    }

    @GetMapping("/{id}")
    public ApiResponse<TrustServicesCriteriaResponse> getById(
            @PathVariable Long id
    ) {
        return ApiResponse.success(
                "Fetched successfully",
                service.getById(id)
        );
    }

    @PutMapping("/{id}")
    public ApiResponse<TrustServicesCriteriaResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody TrustServicesCriteriaRequest request,
            HttpServletRequest httpRequest
    ) {
        Long userId =
                tokenProvider.getUserIdFromToken(
                        tokenProvider.getTokenFromRequest(httpRequest)
                );

        return ApiResponse.success(
                "Updated successfully",
                service.update(id, request, userId)
        );
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(
            @PathVariable Long id,
            @RequestParam String reason,
            HttpServletRequest httpRequest
    ) {
        Long userId =
                tokenProvider.getUserIdFromToken(
                        tokenProvider.getTokenFromRequest(httpRequest)
                );
        service.delete(id,reason,userId);
        return ApiResponse.success("Deleted successfully", null);
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<TrustServicesCriteriaResponse> toggleStatus(
            @PathVariable Long id,
            HttpServletRequest httpRequest
    ) {
        Long userId =
                tokenProvider.getUserIdFromToken(
                        tokenProvider.getTokenFromRequest(httpRequest)
                );

        return ApiResponse.success(
                "Status updated",
                service.toggleStatus(id, userId)
        );
    }
}