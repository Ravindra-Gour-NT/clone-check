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
import com.nucleusteq.isms.utils.JwtTokenProvider;

import java.util.List;

@RestController
@RequestMapping("/api/control-families")
@RequiredArgsConstructor
public class ControlFamilyController {

    private final ControlFamilyService service;
    private final JwtTokenProvider tokenProvider;

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public ResponseEntity<List<ControlFamilyResponse>> list(HttpServletRequest httpRequest) {
        Long userId = tokenProvider.getUserIdFromToken(tokenProvider.getTokenFromRequest(httpRequest)); //extracting JWT
        return ResponseEntity.ok(service.listAll());
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ResponseEntity<ControlFamilyResponse> create(@Valid @RequestBody ControlFamilyRequest request, HttpServletRequest httpRequest) {
        Long userId = tokenProvider.getUserIdFromToken(tokenProvider.getTokenFromRequest(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.create(request));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/{id}")
    public ResponseEntity<ControlFamilyResponse> getById(@PathVariable Long id, HttpServletRequest httpRequest) {
        Long userId = tokenProvider.getUserIdFromToken(tokenProvider.getTokenFromRequest(httpRequest));
        return ResponseEntity.ok(service.getById(id));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public ResponseEntity<ControlFamilyResponse> update(@PathVariable Long id, @Valid @RequestBody ControlFamilyRequest request, HttpServletRequest httpRequest) {
        Long userId = tokenProvider.getUserIdFromToken(tokenProvider.getTokenFromRequest(httpRequest));
        return ResponseEntity.ok(service.update(id, request));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, HttpServletRequest httpRequest) {
        Long userId = tokenProvider.getUserIdFromToken(tokenProvider.getTokenFromRequest(httpRequest));
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

//    @PreAuthorize("hasRole('ADMIN')")
//    @PatchMapping("/{id}/status")
//    public ResponseEntity<ControlFamilyResponse> toggleStatus(@PathVariable Long id, @RequestBody Map<String, String> statusRequest) {
//        return ResponseEntity.ok(service.toggleStatus(id, statusRequest.get("status")));
//    }
}
