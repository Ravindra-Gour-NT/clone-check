package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.DepartmentRequestDto;
import com.nucleusteq.isms.dto.DepartmentResponseDto;
import com.nucleusteq.isms.service.DepartmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/departments")
@RequiredArgsConstructor
public class DepartmentController {

    private final DepartmentService departmentService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DepartmentResponseDto createDepartment(
            @Valid @RequestBody
            DepartmentRequestDto requestDto
    ) {

        return departmentService
                .createDepartment(requestDto);
    }

    @GetMapping
    public List<DepartmentResponseDto>
    getAllDepartments() {

        return departmentService
                .getAllDepartments();
    }

    @GetMapping("/{id}")
    public DepartmentResponseDto getDepartmentById(
            @PathVariable Long id
    ) {

        return departmentService
                .getDepartmentById(id);
    }

    @PutMapping("/{id}")
    public DepartmentResponseDto updateDepartment(
            @PathVariable Long id,
            @Valid @RequestBody
            DepartmentRequestDto requestDto
    ) {

        return departmentService
                .updateDepartment(id, requestDto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDepartment(
            @PathVariable Long id
    ) {

        departmentService.deleteDepartment(id);
    }
}