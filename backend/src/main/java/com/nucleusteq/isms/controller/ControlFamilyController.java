package com.nucleusteq.isms.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.nucleusteq.isms.service.ControlFamilyService;
import com.nucleusteq.isms.dto.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/control-families")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ORG_ADMIN', 'PORTAL_ADMIN','DEPT_HEAD')")
public class ControlFamilyController{

    private final ControlFamilyService service;

    @GetMapping
    public ResponseEntity<List<ControlFamilyResponse>> list(HttpServletRequest httpRequest) {
        return ResponseEntity.ok(service.listAll());
    }

    @PostMapping
    public ResponseEntity<ControlFamilyResponse> create(@Valid @RequestBody ControlFamilyRequest request, HttpServletRequest httpRequest) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.create(request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ControlFamilyResponse> getById(@PathVariable Long id, HttpServletRequest httpRequest) {
        return ResponseEntity.ok(service.getById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ControlFamilyResponse> update(@PathVariable Long id, @Valid @RequestBody ControlFamilyRequest request, HttpServletRequest httpRequest) {
        return ResponseEntity.ok(service.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id,@RequestParam String reason) {
        service.delete(id,reason);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ControlFamilyResponse> toggleStatus(
            @PathVariable Long id) {
        return ResponseEntity.ok(service.toggleStatus(id));
    }
}