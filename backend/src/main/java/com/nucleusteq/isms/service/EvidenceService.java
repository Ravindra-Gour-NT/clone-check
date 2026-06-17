package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.EvidenceResponseDTO;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.*;
import com.nucleusteq.isms.repository.EvidenceRepository;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.ProjectControlRepository;
import com.nucleusteq.isms.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class EvidenceService {
    @Autowired
    private EvidenceRepository evidenceRepository;
    @Autowired
    private ProjectControlRepository projectControlRepository;
    @Autowired
    private OrganizationRepository organizationRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private FileStorageService fileStorageService;

    @Transactional
    public EvidenceResponseDTO createEvidence(@NonNull MultipartFile file, Long projectControlId, Long organizationId) throws IOException {
        log.info("Creating new Evidence: {}", file.getOriginalFilename());

        Organization organization =
                organizationRepository.findById(
                                organizationId
                        )
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Organization not found with id: "
                                                + organizationId
                                ));

        ProjectControl projectControl =
                projectControlRepository.findById(
                                projectControlId
                        )
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "ProjectControl not found with id: "
                                                + projectControlId
                                ));

        User user =
                userRepository.findById(
                                projectControl.getAssignedUser().getUserId()
                        )
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Uploaded By User Id not found with id: "
                                                + projectControl.getAssignedUser().getUserId()
                                ));

        log.info("EvidenceFile: request received projectControlId={} organizationId={} originalFilename={} contentType={} size={}",
                projectControlId, organizationId,
                !file.isEmpty() ? file.getOriginalFilename() : null,
                !file.isEmpty() ? file.getContentType() : null,
                !file.isEmpty() ? file.getSize() : null);

        try {
            String path = fileStorageService.saveEvidenceFile(file, projectControlId, organizationId);
            log.info("Evidence: success projectControlId={} organizationId={} fileUrl={}", projectControlId, organizationId, path);
            Evidence evidenceRequest= Evidence.builder()
                    .projectControl(projectControl)
                    .organization(organization)
                    .fileName(file.getName())
                    .fileUrl(path)
                    .description(file.getResource().getDescription())
                    .uploadedBy(user)
                    .build();
            Evidence evidence= evidenceRepository.save(evidenceRequest);
            log.debug("Evidence created successfully with ID: {}", evidence.getId());
            return mapToDto(evidence);
        } catch (Exception ex) {
            log.error("Evidence: failed for projectControlId={} organizationId={} - {}", projectControlId, organizationId, ex.getMessage(), ex);
            if (ex instanceof IOException) {
                throw (IOException) ex;
            }
            throw new IOException("Failed to attach evidence file", ex);
        }
    }

    public List<EvidenceResponseDTO> getAllEvidence(Long projectControlId) {
        ProjectControl projectControl =
                projectControlRepository.findById(
                                projectControlId
                        )
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "ProjectControl not found with id: "
                                                + projectControlId
                                ));
        return evidenceRepository.findAllByProjectControlId(projectControlId)
                .stream()
                .map(this::mapToDto)
                .toList();
    }

    /**
     * Return all Evidence entities. This is used by the controller endpoint
     * that should return raw entity JSON for /api/evidence.
     */
    public List<Evidence> getAllEvidence() {
        return evidenceRepository.findAll();
    }

    public EvidenceResponseDTO getEvidenceById(Long id) {
        Evidence evidence= evidenceRepository.findById(id)
                .orElseThrow(() ->
                new ResourceNotFoundException(
                        "Evidence not found with id: "
                                + id
                ));
        return mapToDto(evidence);
    }

    public void deleteEvidence(Long id) {
        Evidence evidence =
                evidenceRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Evidence not found with id: "
                                                + id
                                ));

        evidenceRepository.delete(evidence);
    }

    private EvidenceResponseDTO mapToDto(Evidence evidence) {
        return EvidenceResponseDTO.builder()
                .id(evidence.getId())
                .fileName(evidence.getFileName())
                .fileUrl(evidence.getFileUrl())
                .description(evidence.getDescription())
                .uploadedAt(evidence.getUploadedAt())
                .build();
    }
}
