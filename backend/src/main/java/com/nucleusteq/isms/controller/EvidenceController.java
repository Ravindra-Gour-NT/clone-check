package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.*;
import com.nucleusteq.isms.model.Evidence;
import com.nucleusteq.isms.service.EvidenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/evidence")
@RequiredArgsConstructor
public class EvidenceController {
    private final EvidenceService evidenceService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EvidenceResponseDTO createEvidence(
            @RequestParam("file") MultipartFile file,
            @RequestParam("projectControlId") Long projectControlId,
            @RequestParam("organizationId") Long organizationId
    ) throws IOException {

        return evidenceService.createEvidence(file, projectControlId, organizationId);
    }

    // Return all Evidence entities
    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public List<Evidence> getAllEvidence() {
        return evidenceService.getAllEvidence();
    }

    // Return evidence for a specific project control (DTO)
    @GetMapping("/project-control/{projectControlId}")
    @ResponseStatus(HttpStatus.OK)
    public List<EvidenceResponseDTO> getAllEvidenceByProjectControl(@PathVariable Long projectControlId) {
        return evidenceService.getAllEvidence(projectControlId);
    }

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public EvidenceResponseDTO getEvidenceById(
            @PathVariable Long id
    ) {

        return evidenceService
                .getEvidenceById(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEvidence(
            @PathVariable Long id
    ) {

        evidenceService.deleteEvidence(id);
    }


}
