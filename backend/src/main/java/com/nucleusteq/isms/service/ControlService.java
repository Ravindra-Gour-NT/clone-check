package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.ControlDTO;
import com.nucleusteq.isms.dto.ControlCreateRequest;
import com.nucleusteq.isms.dto.ControlEvidenceDTO;
import com.nucleusteq.isms.dto.ControlEvidenceItemRequest;
import com.nucleusteq.isms.dto.ControlStatusUpdateRequest;
import com.nucleusteq.isms.dto.ControlUpdateRequest;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.*;
import com.nucleusteq.isms.model.Control.ControlStatus;
import com.nucleusteq.isms.model.ControlEvidence.EvidenceType;
import com.nucleusteq.isms.config.CacheConfig;
import com.nucleusteq.isms.repository.*;
import com.opencsv.CSVReader;
import com.nucleusteq.isms.utils.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ControlService {

    private static final Logger log = LoggerFactory.getLogger(ControlService.class);

    @Autowired
    private ControlRepository controlRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PolicyRepository policyRepository;

    @Autowired
    private TrustServicesCriteriaRepository trustServicesCriteriaRepository;

    @Autowired
    private ControlFamiliesRepository controlFamiliesRepository;

    @Autowired
    private ControlEvidenceRepository controlEvidenceRepository;

    // GET ALL CONTROLS (single query with associations; no evidence for list)
    @Transactional(readOnly = true)
    public List<ControlDTO> getAllControls() {
        return controlRepository.findAllWithAssociations()
                .stream()
                .map(c -> convertToDTO(c, false))
                .collect(Collectors.toList());
    }

    // GET CONTROLS BY POLICY
    @Transactional(readOnly = true)
    public List<ControlDTO> getControlsByPolicy(Long policyId) {
        return controlRepository.findByPolicyPolicyIdWithAssociations(policyId)
                .stream()
                .map(c -> convertToDTO(c, false))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ControlDTO> searchControls(String keyword) {
        return controlRepository.searchControlsWithAssociations(keyword)
                .stream()
                .map(c -> convertToDTO(c, false))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ControlDTO> getExternalAuditQueue() {
        return controlRepository.findByStatusWithAssociations(ControlStatus.APPROVED)
                .stream()
                .map(c -> convertToDTO(c, false))
                .collect(Collectors.toList());
    }

    // GET BY ID (control+associations in one query, evidence in second — no N+1)
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheConfig.CACHE_CONTROL, key = "#id")
    public ControlDTO getControlById(Long id) {
        Control control = controlRepository.findByIdWithAssociations(id)
                .orElseThrow(() -> new ResourceNotFoundException("Control not found"));
        return convertToDTO(control, true);
    }

    // CREATE CONTROL
    @Transactional
    @CacheEvict(cacheNames = { CacheConfig.CACHE_CONTROLS, CacheConfig.CACHE_CONTROL }, allEntries = true)
    public ControlDTO createControl(ControlCreateRequest request) {

        if (request.getControlCode() == null || request.getControlCode().isEmpty())
            throw new ResourceNotFoundException("Control code required");

        if (request.getControlStatement() == null || request.getControlStatement().isEmpty())
            throw new ResourceNotFoundException("Control statement required");

        if (controlRepository.findByControlCode(request.getControlCode()).isPresent())
            throw new ResourceNotFoundException("Control code already exists");

        Policy policy = null;
        if (request.getPolicyId() != null) {
            policy = policyRepository.findById(request.getPolicyId())
                    .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));
        }

        ControlFamilies family = controlFamiliesRepository.findById(request.getControlFamilyId())
                .orElseThrow(() -> new ResourceNotFoundException("Control family not found"));

        String email = SecurityUtils.getCurrentUserEmail();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Control control = new Control();

        control.setPolicy(policy);
        control.setControlFamilies(family);
        control.setEvidenceExamples(request.getEvidenceExamples());
        control.setRelationshipToOtherControls(request.getRelationshipToOtherControls());
        control.setCreatedBy(user);
        control.setUpdatedBy(user);

        control.setControlCode(request.getControlCode());
        control.setControlObjective(request.getControlObjective());
        control.setControlStatement(request.getControlStatement());
        control.setControlDefinition(request.getControlDefinition());
        control.setControlPurpose(request.getControlPurpose());
        control.setKeyComponents(request.getKeyComponents());
        control.setImplementation(request.getImplementation());
        control.setFaq(request.getFaq());
        control.setChecklist(request.getChecklist());
        control.setPitfalls(request.getPitfalls());
        control.setIsActive(request.getIsActive());


        if (request.getTrustServicesCriteriaId() != null) {

            TrustServicesCriteria tsc =
                    trustServicesCriteriaRepository
                            .findById(request.getTrustServicesCriteriaId())
                            .orElseThrow(() -> new ResourceNotFoundException("Trust Services Criteria not found"));

            control.setTrustServicesCriteria(tsc);

        }

        control = controlRepository.save(control);

        List<ControlEvidenceItemRequest> evidencePoints = request.getEvidencePoints();
        if (evidencePoints != null && !evidencePoints.isEmpty()) {
            log.info("Create control {}: received {} evidence point(s), saving to control_evidence", control.getControlId(), evidencePoints.size());
            saveEvidencePoints(control, evidencePoints);
        } else if (request.getEvidenceExamples() != null && !request.getEvidenceExamples().trim().isEmpty()) {
            List<ControlEvidenceItemRequest> parsed = parseEvidenceExamplesToPoints(request.getEvidenceExamples());
            if (!parsed.isEmpty()) {
                log.info("Create control {}: no evidencePoints in request; parsed {} point(s) from evidenceExamples into control_evidence", control.getControlId(), parsed.size());
                saveEvidencePoints(control, parsed);
            }
        }
        return convertToDTO(control);

    }

    // UPDATE CONTROL
    @Transactional
    @CacheEvict(cacheNames = { CacheConfig.CACHE_CONTROLS, CacheConfig.CACHE_CONTROL }, allEntries = true)
    public ControlDTO updateControl(Long id, ControlUpdateRequest request) {

        Control control = controlRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Control not found"));

        String email = SecurityUtils.getCurrentUserEmail();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        control.setUpdatedBy(user);

        if (request.getTrustServicesCriteriaId() != null) {

            TrustServicesCriteria tsc =
                    trustServicesCriteriaRepository
                            .findById(request.getTrustServicesCriteriaId())
                            .orElseThrow(() -> new ResourceNotFoundException("Trust Services Criteria not found"));

            control.setTrustServicesCriteria(tsc);

        }

        if (request.getControlFamilyId() != null) {

            ControlFamilies family =
                    controlFamiliesRepository
                            .findById(request.getControlFamilyId())
                            .orElseThrow(() -> new ResourceNotFoundException("Control Family not found"));

            control.setControlFamilies(family);

        }

        if (request.getControlObjective() != null)
            control.setControlObjective(request.getControlObjective());

        if (request.getControlStatement() != null)
            control.setControlStatement(request.getControlStatement());

        if (request.getControlDefinition() != null)
            control.setControlDefinition(request.getControlDefinition());

        if (request.getControlPurpose() != null)
            control.setControlPurpose(request.getControlPurpose());

        if (request.getKeyComponents() != null)
            control.setKeyComponents(request.getKeyComponents());

        if (request.getImplementation() != null)
            control.setImplementation(request.getImplementation());

        if (request.getFaq() != null)
            control.setFaq(request.getFaq());

        if (request.getChecklist() != null)
            control.setChecklist(request.getChecklist());

        if (request.getPitfalls() != null)
            control.setPitfalls(request.getPitfalls());

        if (request.getEvidenceExamples() != null)
            control.setEvidenceExamples(request.getEvidenceExamples());

        if (request.getRelationshipToOtherControls() != null)
            control.setRelationshipToOtherControls(request.getRelationshipToOtherControls());

        if (request.getIsActive() != null)
            control.setIsActive(request.getIsActive());

        if (request.getEvidencePoints() != null) {
            controlEvidenceRepository.deleteByControlControlId(id);
            saveEvidencePoints(control, request.getEvidencePoints());
        }

        control = controlRepository.save(control);
        return convertToDTO(control);
    }
    // Control Filters
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheConfig.CACHE_CONTROLS, key = "#policyId + '-' + #familyId + '-' + #criteriaId + '-' + #status + '-' + #isActive")
    public List<ControlDTO> getControlsWithFilters(
            Long policyId,
            Long familyId,
            Long criteriaId,
            String status,
            Boolean isActive
    ) {

        List<Control> controls = controlRepository.findAllWithAssociations();

        if (policyId != null) {

            controls = controls.stream()
                    .filter(c ->
                            c.getPolicy() != null &&
                                    c.getPolicy().getPolicyId().equals(policyId))
                    .collect(Collectors.toList());
        }

        if (familyId != null) {

            controls = controls.stream()
                    .filter(c ->
                            c.getControlFamilies() != null &&
                                    c.getControlFamilies().getControlFamilyId().equals(familyId))
                    .collect(Collectors.toList());
        }

        if (criteriaId != null) {

            controls = controls.stream()
                    .filter(c ->
                            c.getTrustServicesCriteria() != null &&
                                    c.getTrustServicesCriteria().getTrustServicesCriteriaId().equals(criteriaId))
                    .collect(Collectors.toList());
        }

        if (status != null) {

            ControlStatus enumStatus =
                    ControlStatus.valueOf(status.toUpperCase());

            controls = controls.stream()
                    .filter(c -> c.getStatus() == enumStatus)
                    .collect(Collectors.toList());
        }

        if (isActive != null) {

            controls = controls.stream()
                    .filter(c ->
                            c.getIsActive() != null &&
                                    c.getIsActive().equals(isActive))
                    .collect(Collectors.toList());
        }

        return controls.stream()
                .map(c -> convertToDTO(c, false))
                .collect(Collectors.toList());
    }

    // DELETE
    @Transactional
    @CacheEvict(cacheNames = { CacheConfig.CACHE_CONTROLS, CacheConfig.CACHE_CONTROL }, allEntries = true)
    public void deleteControl(Long id) {

        Control control = controlRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Control not found"));

        controlRepository.delete(control);
    }

    // STATUS UPDATE
    @Transactional
    @CacheEvict(cacheNames = { CacheConfig.CACHE_CONTROLS, CacheConfig.CACHE_CONTROL }, allEntries = true)
    public ControlDTO updateStatus(Long id, ControlStatusUpdateRequest request) {

        Control control = controlRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Control not found"));

        if (request.getReason() == null || request.getReason().trim().isEmpty()) {
            throw new RuntimeException("Reason is required for status change");
        }

        control.setStatus(request.getStatus());
        control.setStatusReason(request.getReason());

        return convertToDTO(controlRepository.save(control));
    }


    // CSV UPLOAD
    @Transactional
    @CacheEvict(cacheNames = { CacheConfig.CACHE_CONTROLS, CacheConfig.CACHE_CONTROL }, allEntries = true)
    public List<ControlDTO> uploadControlsFromCSV(
            MultipartFile file,
            Long policyId) {

        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase().endsWith(".csv")) {
            throw new ResourceNotFoundException("Only CSV file allowed");
        }

        Policy policy = policyRepository.findById(policyId)
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));

        String email = SecurityUtils.getCurrentUserEmail();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        List<ControlDTO> successList = new ArrayList<>();
        List<String> errorList = new ArrayList<>();

        try (CSVReader reader =
                     new CSVReader(
                             new InputStreamReader(file.getInputStream()))) {

            String[] row;
            int rowNumber = 0;
            boolean header = true;

            while ((row = reader.readNext()) != null) {
                rowNumber++;
                if (header) {
                    header = false;
                    continue;
                }
                try {
                    // Validate column count safely
                    if (row.length < 4) {

                        errorList.add(
                                "Row " + rowNumber +
                                        ": insufficient columns");

                        continue;
                    }

                    String code = row[0] != null ? row[0].trim() : "";
                    String statement = row[1] != null ? row[1].trim() : "";
                    Long familyId = Long.parseLong(row[2].trim());
                    Long tscId = Long.parseLong(row[3].trim());

                    ControlFamilies family =
                            controlFamiliesRepository.findById(familyId)
                                    .orElseThrow(() ->
                                            new ResourceNotFoundException("Control family not found: " + familyId));

                    TrustServicesCriteria tsc =
                            trustServicesCriteriaRepository.findById(tscId)
                                    .orElseThrow(() ->
                                            new ResourceNotFoundException("TSC not found: " + tscId));

                    if (controlRepository.findByControlCode(code).isPresent())
                        throw new ResourceNotFoundException("Duplicate code");


                    Control control = new Control();

                    control.setPolicy(policy);
                    control.setControlFamilies(family);
                    control.setTrustServicesCriteria(tsc);
                    control.setCreatedBy(user);
                    control.setUpdatedBy(user);
                    control.setControlCode(code);
                    control.setControlStatement(statement);
                    control.setIsActive(true);

                    Control saved = controlRepository.save(control);

                    successList.add(convertToDTO(saved));

                } catch (Exception ex) {
                    errorList.add(
                            "Row " + rowNumber + ": " + ex.getMessage()
                    );
                }

            }
        } catch (Exception ex) {
            throw new ResourceNotFoundException("CSV upload failed:"+ex.getMessage());
        }

        if(successList.isEmpty()) {
            throw new ResourceNotFoundException("No controls uploaded. Errors: " + errorList);
        }

        if (!errorList.isEmpty()) {
            System.out.println("CSV Upload Errors:");
            errorList.forEach(System.out::println);
        }

        return successList;
    }

    // CONVERT TO DTO (includeEvidence=false for list APIs to avoid N+1)
    private ControlDTO convertToDTO(Control control) {
        return convertToDTO(control, true);
    }

    private ControlDTO convertToDTO(Control control, boolean includeEvidence) {
        ControlDTO dto = new ControlDTO();

        dto.setId(control.getControlId());
        dto.setControlCode(control.getControlCode());
        dto.setControlStatement(control.getControlStatement());
        dto.setControlObjective(control.getControlObjective());
        dto.setControlDefinition(control.getControlDefinition());
        dto.setControlPurpose(control.getControlPurpose());
        dto.setKeyComponents(control.getKeyComponents());
        dto.setImplementation(control.getImplementation());
        dto.setFaq(control.getFaq());
        dto.setChecklist(control.getChecklist());
        dto.setPitfalls(control.getPitfalls());
        dto.setEvidenceExamples(control.getEvidenceExamples());
        dto.setRelationshipToOtherControls(control.getRelationshipToOtherControls());

        if (includeEvidence) {
            List<ControlEvidence> evidenceList = controlEvidenceRepository.findByControlControlIdOrderByTypeAscSortOrderAsc(control.getControlId());
            dto.setEvidencePoints(evidenceList.stream()
                    .map(ev -> toEvidenceDTO(ev, control.getControlId()))
                    .collect(Collectors.toList()));
        } else {
            dto.setEvidencePoints(List.of());
        }
        dto.setStatus(
                control.getStatus() != null ?
                        control.getStatus().name() : null
        );
        dto.setStatusReason(control.getStatusReason());
        dto.setIsActive(control.getIsActive());
        dto.setCreatedAt(control.getCreatedAt());
        dto.setUpdatedAt(control.getUpdatedAt());

        if (control.getPolicy() != null) {
            dto.setPolicyId(control.getPolicy().getPolicyId());
            dto.setPolicyName(control.getPolicy().getName());
        }

        if (control.getTrustServicesCriteria() != null) {

            dto.setTrustServicesCriteriaId(
                    control.getTrustServicesCriteria().getTrustServicesCriteriaId());

            dto.setTrustServicesCriteriaName(
                    control.getTrustServicesCriteria().getName());
        }

        if (control.getControlFamilies() != null) {

            dto.setControlFamilyId(
                    control.getControlFamilies().getControlFamilyId());

            dto.setControlFamilyName(
                    control.getControlFamilies().getName());
        }
        return dto;
    }

    /**
     * Parse evidence_examples blob into individual evidence points (one per line).
     * Splits on "Supplementary Evidence" to separate primary vs supplementary; each line becomes one row in control_evidence.
     */
    private List<ControlEvidenceItemRequest> parseEvidenceExamplesToPoints(String evidenceExamples) {
        if (evidenceExamples == null || evidenceExamples.trim().isEmpty()) return List.of();
        String trimmed = evidenceExamples.trim();
        List<ControlEvidenceItemRequest> out = new ArrayList<>();
        String primaryBlock;
        String supplementaryBlock = "";
        int suppIdx = trimmed.toLowerCase().indexOf("supplementary evidence");
        if (suppIdx >= 0) {
            primaryBlock = trimmed.substring(0, suppIdx).trim();
            String after = trimmed.substring(suppIdx);
            supplementaryBlock = after.replaceFirst("(?i)^[^\\n]*\\n?", "").trim();
        } else {
            primaryBlock = trimmed;
        }
        primaryBlock = primaryBlock.replaceFirst("(?i)^\\s*\\*?\\*?Primary Evidence\\*?\\*?\\s*:?\\s*", "").trim();
        int sortOrder = 0;
        for (String line : primaryBlock.split("\\r?\\n")) {
            String desc = line.trim();
            if (!desc.isEmpty()) {
                out.add(controlEvidenceItem("PRIMARY", desc, sortOrder++));
            }
        }
        for (String line : supplementaryBlock.split("\\r?\\n")) {
            String desc = line.trim();
            if (!desc.isEmpty()) {
                out.add(controlEvidenceItem("SUPPLEMENTARY", desc, sortOrder++));
            }
        }
        return out;
    }

    private ControlEvidenceItemRequest controlEvidenceItem(String type, String description, int sortOrder) {
        ControlEvidenceItemRequest req = new ControlEvidenceItemRequest();
        req.setType(type);
        req.setDescription(description);
        req.setSortOrder(sortOrder);
        return req;
    }

    private void saveEvidencePoints(Control control, List<ControlEvidenceItemRequest> items) {
        if (items == null || items.isEmpty()) return;
        int saved = 0;
        int index = 0;
        for (ControlEvidenceItemRequest req : items) {
            if (req == null || (req.getDescription() != null && req.getDescription().trim().isEmpty())) continue;
            ControlEvidence ev = new ControlEvidence();
            ev.setControl(control);
            ev.setType(parseEvidenceType(req.getType()));
            ev.setDescription(req.getDescription() != null ? req.getDescription().trim() : "");
            ev.setSortOrder(req.getSortOrder() != null ? req.getSortOrder() : index);
            controlEvidenceRepository.save(ev);
            saved++;
            index++;
        }
        if (saved > 0) {
            log.info("Saved {} evidence point(s) to control_evidence for control_id={}", saved, control.getControlId());
        }
    }

    private ControlEvidence.EvidenceType parseEvidenceType(String type) {
        if (type == null) return EvidenceType.PRIMARY;
        try {
            return EvidenceType.valueOf(type.toUpperCase().trim());
        } catch (IllegalArgumentException e) {
            return EvidenceType.PRIMARY;
        }
    }

    private ControlEvidenceDTO toEvidenceDTO(ControlEvidence e, Long controlId) {
        ControlEvidenceDTO dto = new ControlEvidenceDTO();
        dto.setId(e.getId());
        dto.setControlId(controlId);
        dto.setType(e.getType() != null ? e.getType().name() : null);
        dto.setDescription(e.getDescription());
        dto.setSortOrder(e.getSortOrder());
        dto.setAttachmentFileKey(e.getAttachmentFileKey());
        return dto;
    }
}