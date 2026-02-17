package com.nucleusteq.isms.controller;


import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.nucleusteq.isms.service.ControlFamilyService;
import com.nucleusteq.isms.dto.*;

import java.util.List;


@RestController
@RequestMapping("/api/control-families")
@RequiredArgsConstructor
public class ControlFamilyController {

    private final ControlFamilyService service;


    @GetMapping
    public ResponseEntity<List<ControlFamilyResponse>> list() {
        return ResponseEntity.ok(service.listAll());
    }


    @PostMapping
    public ResponseEntity<ControlFamilyResponse> create(@Valid @RequestBody ControlFamilyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.create(request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ControlFamilyResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ControlFamilyResponse> update(@PathVariable Long id, @Valid @RequestBody ControlFamilyRequest request) {
        return ResponseEntity.ok(service.update(id, request));
    }


//    @PatchMapping("/{id}/status")
//    public ResponseEntity<ControlFamilyResponse> toggleStatus(@PathVariable Long id, @RequestBody Map<String, String> statusRequest) {
//        return ResponseEntity.ok(service.toggleStatus(id, statusRequest.get("status")));
//    }


    @DeleteMapping("/{id}")
    public ResponseEntity<ControlFamilyResponse> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }


}
