package com.nucleusteq.isms.controller;


import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.nucleusteq.isms.service.ControlFamilyService;
import com.nucleusteq.isms.dto.*;


@RestController
@RequestMapping("/api/control-families")
@RequiredArgsConstructor
public class ControlFamilyController {

    private final ControlFamilyService service;

    @PostMapping
    public ResponseEntity<ControlFamilyResponse> create(
            @RequestBody ControlFamilyRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.create(request));
    }

    @GetMapping("/{id}")
    public ControlFamilyResponse getById(@PathVariable Long id) {
        return service.getById(id);
    }
}
