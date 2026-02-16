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

    @GetMapping
    public ResponseEntity<List<ControlDTO>> getAllControls() {
        return ResponseEntity.ok(controlService.getAllControls());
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


    @GetMapping("/framework/{frameworkId}")
    public ResponseEntity<List<ControlDTO>> getControlsByFramework(@PathVariable Long frameworkId) {
        return ResponseEntity.ok(controlService.getControlsByFramework(frameworkId));
    }

    @GetMapping("/search")
    public ResponseEntity<List<ControlDTO>> searchControls(@RequestParam String keyword) {
        return ResponseEntity.ok(controlService.searchControls(keyword));
    }

    @PostMapping
    public ResponseEntity<ControlDTO> createControl(@RequestBody ControlCreateRequest request) {
        return ResponseEntity.ok(controlService.createControl(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ControlDTO> updateControl(
            @PathVariable Long id,
            @RequestBody ControlUpdateRequest request) {
        return ResponseEntity.ok(controlService.updateControl(id, request));
    }

    @GetMapping("/external-audit-queue")
    public List<ControlDTO> getExternalAuditQueue() {

        return controlService.getExternalAuditQueue();

    }


    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteControl(@PathVariable Long id) {
        controlService.deleteControl(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/upload-csv")
    public ResponseEntity<List<ControlDTO>> uploadControlsFromCSV(
            @RequestParam("file") MultipartFile file,
            @RequestParam("frameworkId") Long frameworkId) {
        return ResponseEntity.ok(controlService.uploadControlsFromCSV(file, frameworkId));
    }
}