package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.ApiResponse;
import com.nucleusteq.isms.dto.template.ControlSummaryDto;
import com.nucleusteq.isms.service.ControlsLibraryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/controls-library")
@RequiredArgsConstructor
public class ControlsLibraryController {

    private final ControlsLibraryService controlsLibraryService;

    /** Global control catalog used to build project templates. Optional framework filter (e.g. SOC2). */
    @GetMapping
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN', 'DEPT_HEAD')")
    public ResponseEntity<ApiResponse<List<ControlSummaryDto>>> listGlobal(
            @RequestParam(required = false) String framework) {
        return ResponseEntity.ok(ApiResponse.success(
                "Controls library fetched successfully",
                controlsLibraryService.listGlobal(framework)));
    }
}
