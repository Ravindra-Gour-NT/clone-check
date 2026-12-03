package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.DepartmentRequestDto;
import com.nucleusteq.isms.dto.DepartmentRenameRequestDto;
import com.nucleusteq.isms.dto.DepartmentResponseDto;
import com.nucleusteq.isms.dto.DepartmentStatusRequestDto;
import com.nucleusteq.isms.service.DepartmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/departments")
@RequiredArgsConstructor
public class DepartmentController {

    private final DepartmentService departmentService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN')")
    public DepartmentResponseDto createDepartment(
            @Valid @RequestBody DepartmentRequestDto requestDto
    ) {
        return departmentService.createDepartment(requestDto);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN', 'DEPT_HEAD')")
    public List<DepartmentResponseDto> getAllDepartments() {
        return departmentService.getAllDepartments();
    }

    @GetMapping("/managed")
    @PreAuthorize("hasRole('DEPT_HEAD')")
    public List<DepartmentResponseDto> getManagedDepartments() {
        return departmentService.getManagedDepartments();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN', 'DEPT_HEAD')")
    public DepartmentResponseDto getDepartmentById(@PathVariable Long id) {
        return departmentService.getDepartmentById(id);
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('PORTAL_ADMIN', 'ORG_ADMIN')")
    public DepartmentResponseDto renameDepartment(
            @PathVariable Long id,
            @Valid @RequestBody DepartmentRenameRequestDto requestDto
    ) {
        return departmentService.renameDepartment(id, requestDto);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public DepartmentResponseDto updateDepartmentStatus(
            @PathVariable Long id,
            @Valid @RequestBody DepartmentStatusRequestDto requestDto
    ) {
        return departmentService.updateDepartmentStatus(id, requestDto);
    }
}
