package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.ControlCreateRequest;
import com.nucleusteq.isms.dto.ControlDTO;
import com.nucleusteq.isms.dto.ControlStatusUpdateRequest;
import com.nucleusteq.isms.dto.ControlUpdateRequest;
import com.nucleusteq.isms.service.ControlService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/controls")
@CrossOrigin(origins = "*", maxAge = 3600)
public class ControlController {

    @Autowired
    private ControlService controlService;
    // Get all the controls
    @GetMapping
    public ResponseEntity<List<ControlDTO>> getAllControls(
            @RequestParam(required = false) Long policyId,
            @RequestParam(required = false) Long familyId,
            @RequestParam(required = false) Long criteriaId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Boolean isActive
    ) {
        return ResponseEntity.ok(
                controlService.getControlsWithFilters(
                        policyId,
                        familyId,
                        criteriaId,
                        status,
                        isActive
                )
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<ControlDTO> getControlById(@PathVariable Long id) {
        return ResponseEntity.ok(controlService.getControlById(id));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ControlDTO> updateStatus(
            @PathVariable Long id,
            @RequestBody ControlStatusUpdateRequest request) {

        return ResponseEntity.ok(
                controlService.updateStatus(id, request.getStatus())
        );
    }


    @GetMapping("/policy/{policyId}")
    public ResponseEntity<List<ControlDTO>> getControlsByPolicy(
            @PathVariable Long policyId) {

        return ResponseEntity.ok(
                controlService.getControlsByPolicy(policyId)
        );

    }

    @GetMapping("/search")
    public ResponseEntity<List<ControlDTO>> searchControls(
            @RequestParam String keyword) {

        return ResponseEntity.ok(
                controlService.searchControls(keyword)
        );

    }

    @PostMapping
    public ResponseEntity<ControlDTO> createControl(@RequestBody ControlCreateRequest request) {
        ControlDTO dto =
                controlService.createControl(request);

        return ResponseEntity
                .status(201)
                .body(dto);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ControlDTO> updateControl(
            @PathVariable Long id,
            @RequestBody ControlUpdateRequest request) {
        ControlDTO dto =
                controlService.updateControl(id, request);

        return ResponseEntity.ok(dto);
    }

    @GetMapping("/external-audit-queue")
    public ResponseEntity<List<ControlDTO>> getExternalAuditQueue() {

        return ResponseEntity.ok(
                controlService.getExternalAuditQueue()
        );

    }


    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteControl(@PathVariable Long id) {
        controlService.deleteControl(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/upload-csv")
    public ResponseEntity<List<ControlDTO>> uploadControlsFromCSV(
            @RequestParam("file") MultipartFile file,
            @RequestParam("policyId") Long policyId) {
        return ResponseEntity.ok(controlService.uploadControlsFromCSV(file, policyId));
    }
}