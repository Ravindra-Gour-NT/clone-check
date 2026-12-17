package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.model.Policy;
import com.nucleusteq.isms.service.FileStorageService;
import com.nucleusteq.isms.service.PolicyService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@PreAuthorize("hasAnyRole('ORG_ADMIN', 'PORTAL_ADMIN','DEPT_HEAD')")
@RequestMapping("/api/policies")
public class PolicyController {

    @Autowired
    private PolicyService service;

    @Autowired
    private FileStorageService fileStorageService;

    @GetMapping
    public List<Policy> getAll() {

        return service.getAll();

    }

    @GetMapping("/{id}")
    public Policy getById(@PathVariable Long id) {

        return service.getById(id);

    }

    @PostMapping
    public ResponseEntity<Policy> create(
            @RequestBody Policy policy) {

        Policy saved =
                service.create(policy);

        return ResponseEntity
                .status(201)
                .body(saved);
    }


    @PutMapping("/{id}")
    public Policy update(
            @PathVariable Long id,
            @RequestBody Policy policy) {

        return service.update(id, policy);

    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @RequestParam(required = false) String reason) {

        service.delete(id, reason != null ? reason : "");

        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/status")
    public Policy updateStatus(
            @PathVariable Long id,
            @RequestBody Policy.Status status) {

        Policy policy = service.getById(id);

        policy.setStatus(status);

        return service.update(id, policy);
    }


    @PostMapping("/{id}/upload")
    public Policy uploadDocument(
            @PathVariable Long id,
            @RequestParam MultipartFile file) throws Exception {

        Policy policy = service.getById(id);
        service.requireManagePolicy(id);
        String path = fileStorageService.savePolicyFile(file);

        return service.updateFilePath(id, path);

    }

    @GetMapping("/{id}/file")
    public ResponseEntity<Resource> getPolicyFile(
            @PathVariable Long id) throws Exception {

        Policy policy = service.getById(id);

        if (policy.getFilePath() == null)
            throw new RuntimeException("No file found");

        Resource resource = fileStorageService.getPolicyFileResource(policy.getFilePath());

        return ResponseEntity.ok()
                .header("Content-Disposition",
                        "inline; filename=\"" +
                                resource.getFilename() + "\"")
                .body(resource);
    }
}
