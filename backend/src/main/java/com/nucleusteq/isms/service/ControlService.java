package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.ControlDTO;
import com.nucleusteq.isms.dto.ControlCreateRequest;
import com.nucleusteq.isms.dto.ControlEvidenceDTO;
import com.nucleusteq.isms.dto.ControlEvidenceItemRequest;
import com.nucleusteq.isms.dto.EvidenceFileItemDTO;
import com.nucleusteq.isms.dto.ControlStatusUpdateRequest;
import com.nucleusteq.isms.dto.ControlUpdateRequest;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.exceptionhandler.AuditLogWriteException;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import com.nucleusteq.isms.service.AuditService;
import com.nucleusteq.isms.utils.AuditConstants;

import org.springframework.core.io.Resource;

import java.io.IOException;
import java.io.InputStreamReader;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
    private DepartmentRepository departmentRepository;

    @Autowired
    private ControlEvidenceRepository controlEvidenceRepository;

    @Autowired
    private EvidenceFileRepository evidenceFileRepository;

    @Autowired
    private ProjectControlEvidenceFileRepository projectControlEvidenceFileRepository;

    @Autowired
    private EvidenceRepository evidenceRepository;

    @Autowired
    private FileStorageService fileStorageService;

    @Autowired
    private ControlsLibraryService controlsLibraryService;

    @Autowired
    private AuditService auditService;

    @Autowired
    private OrganizationCatalogScopeService catalogScope;

    // GET ALL CONTROLS (single query with associations; no evidence for list)
    @Transactional(readOnly = true)
    public List<ControlDTO> getAllControls() {
        return getControlsWithFilters(null, null, null, null, null);
    }

    private List<ControlDTO> mapControls(List<Control> controls) {
        EvidenceCountMaps maps = getEvidenceCountAndAttachmentMaps(controls.stream().map(Control::getControlId).collect(Collectors.toList()));
        Map<String, List<String>> projectNames = catalogScope.projectNamesByControlCodes(
                controls.stream()
                        .map(Control::getControlCode)
                        .filter(java.util.Objects::nonNull)
                        .collect(Collectors.toCollection(java.util.LinkedHashSet::new)));
        boolean useOrgEvidenceCounts = !catalogScope.isPortalAdmin()
                && (catalogScope.isOrganizationAdmin() || catalogScope.isDepartmentHead());
        Map<String, Long> orgEvidenceCounts = useOrgEvidenceCounts
                ? loadCombinedOrgEvidenceCounts(controls)
                : Map.of();
        return controls.stream()
                .map(control -> {
                    long withFile = useOrgEvidenceCounts
                            ? orgEvidenceCounts.getOrDefault(control.getControlCode(), 0L)
                            : maps.withFile.getOrDefault(control.getControlId(), 0L);
                    ControlDTO dto = convertToDTO(
                            control,
                            false,
                            maps.total.getOrDefault(control.getControlId(), 0L),
                            withFile);
                    dto.setProjectNames(projectNames.getOrDefault(
                            control.getControlCode(), List.of()));
                    return dto;
                })
                .collect(Collectors.toList());
    }

    private Map<String, Long> loadCombinedOrgEvidenceCounts(List<Control> controls) {
        Long organizationId = catalogScope.currentOrganizationId();
        java.util.Set<String> controlCodes = controls.stream()
                .map(Control::getControlCode)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        if (organizationId == null || controlCodes.isEmpty()) {
            return Map.of();
        }
        Map<String, java.util.Set<Long>> pointsByCode = new HashMap<>();
        for (Object[] row : projectControlEvidenceFileRepository
                .findDistinctEvidencePointsWithFilesByControlCode(organizationId, controlCodes)) {
            pointsByCode.computeIfAbsent((String) row[0], ignored -> new java.util.HashSet<>())
                    .add(((Number) row[1]).longValue());
        }
        for (Object[] row : evidenceRepository
                .findDistinctSubmittedEvidencePointsByControlCode(organizationId, controlCodes)) {
            pointsByCode.computeIfAbsent((String) row[0], ignored -> new java.util.HashSet<>())
                    .add(((Number) row[1]).longValue());
        }
        Map<String, Long> counts = new HashMap<>();
        pointsByCode.forEach((code, ids) -> counts.put(code, (long) ids.size()));
        return counts;
    }

    // GET CONTROLS BY POLICY
    @Transactional(readOnly = true)
    public List<ControlDTO> getControlsByPolicy(Long policyId) {
        catalogScope.requireCatalogRole();
        return mapControls(catalogScope.visibleControls().stream()
                .filter(control -> control.getPolicy() != null
                        && policyId.equals(control.getPolicy().getPolicyId()))
                .toList());
    }

    @Transactional(readOnly = true)
    public List<ControlDTO> searchControls(String keyword) {
        String query = keyword == null ? "" : keyword.trim().toLowerCase(java.util.Locale.ROOT);
        return mapControls(catalogScope.visibleControls().stream()
                .filter(control -> query.isEmpty()
                        || (control.getControlCode() != null
                        && control.getControlCode().toLowerCase(java.util.Locale.ROOT).contains(query))
                        || (control.getControlStatement() != null
                        && control.getControlStatement().toLowerCase(java.util.Locale.ROOT).contains(query)))
                .toList());
    }

    @Transactional(readOnly = true)
    public List<ControlDTO> getExternalAuditQueue() {
        return mapControls(catalogScope.visibleControls().stream()
                .filter(control -> control.getStatus() == ControlStatus.APPROVED)
                .toList());
    }

    private static class EvidenceCountMaps {
        final Map<Long, Long> total = new HashMap<>();
        final Map<Long, Long> withFile = new HashMap<>();
    }

    private EvidenceCountMaps getEvidenceCountAndAttachmentMaps(List<Long> ids) {
        EvidenceCountMaps maps = new EvidenceCountMaps();
        if (ids == null || ids.isEmpty()) return maps;
        List<Object[]> results = controlEvidenceRepository.countAndAttachmentByControlIdIn(ids);
        for (Object[] row : results) {
            Long controlId = ((Number) row[0]).longValue();
            maps.total.put(controlId, ((Number) row[1]).longValue());
            maps.withFile.put(controlId, ((Number) row[2]).longValue());
        }
        return maps;
    }

    // GET BY ID (control+associations in one query, evidence in second — no N+1)
    @Transactional(readOnly = true)
    public ControlDTO getControlById(Long id) {
        Control control = controlRepository.findByIdWithAssociations(id)
                .orElseThrow(() -> new ResourceNotFoundException("Control not found"));
        if (!catalogScope.canViewControl(control)) {
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "You cannot access this control");
        }
        ControlDTO dto = convertToDTO(control, true);
        dto.setProjectNames(catalogScope.projectNamesByControlCodes(
                        java.util.Set.of(control.getControlCode()))
                .getOrDefault(control.getControlCode(), List.of()));
        dto.setDepartmentAssignments(
                catalogScope.departmentAssignmentsByControlCode(control.getControlCode()));
        return dto;
    }

    // CREATE CONTROL
    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.CACHE_CONTROLS, CacheConfig.CACHE_CONTROL}, allEntries = true)
    public ControlDTO createControl(ControlCreateRequest request) {
        catalogScope.requireCanCreateCustomRecord();

        if (request.getControlCode() == null || request.getControlCode().isEmpty())
            throw new ResourceNotFoundException("Control code required");

        if (request.getControlStatement() == null || request.getControlStatement().isEmpty())
            throw new ResourceNotFoundException("Control statement required");

        if (controlRepository.existsByControlCodeAndSourceControlIsNull(request.getControlCode()))
            throw new ResourceNotFoundException("Control code already exists");

        Policy policy = null;
        if (request.getPolicyId() != null) {
            policy = policyRepository.findById(request.getPolicyId())
                    .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));
        }
        if (!catalogScope.isPortalAdmin() && policy == null) {
            throw new IllegalArgumentException("A custom control must belong to an organization policy");
        }
        if (policy != null && !catalogScope.isPortalAdmin()) {
            catalogScope.requireCanUsePolicyForCustomControl(policy);
        }

        ControlFamilies family = controlFamiliesRepository.findById(request.getControlFamilyId())
                .orElseThrow(() -> new ResourceNotFoundException("Control family not found"));
        if (!catalogScope.isPortalAdmin()) {
            if (!catalogScope.canViewFamily(family)) {
                throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                        "You cannot associate this control family with your custom control");
            }
        }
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
        if (!catalogScope.isPortalAdmin()) {
            if (user.getOrganization() == null
                    || !java.util.Objects.equals(
                    catalogScope.currentOrganizationId(),
                    user.getOrganization().getId())) {
                throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                        "Your account is not associated with this organization");
            }
            control.setOrganization(user.getOrganization());
        }
        if (catalogScope.isDepartmentHeadOnly()) {
            java.util.Set<Long> departmentIds = catalogScope.currentDepartmentIds();
            if (departmentIds.isEmpty()) {
                throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                        "A department assignment is required to create a department control");
            }
            List<Department> departments = departmentRepository.findAllById(departmentIds);
            if (departments.size() != departmentIds.size()) {
                throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                        "One or more assigned departments could not be found");
            }
            control.setDepartmentScopes(departments);
        }

        control.setControlCode(request.getControlCode());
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
            if (!catalogScope.isPortalAdmin()) {
                if (!catalogScope.canViewCriteria(tsc)) {
                    throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                            "You cannot associate this criterion with your custom control");
                }
            }
            control.setTrustServicesCriteria(tsc);
        }

        control = controlRepository.save(control);
        controlsLibraryService.syncFromControl(control);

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
        auditService.record(
                AuditConstants.ENTITY_CONTROL,
                control.getControlId(),
                catalogScope.currentOrganizationId(),
                AuditConstants.ACTION_CREATE,
                null,
                null,
                AuditService.values(
                        "controlCode", control.getControlCode(),
                        "controlStatement", control.getControlStatement(),
                        "policyId", policy != null ? policy.getPolicyId() : null,
                        "controlFamilyId", family.getControlFamilyId(),
                        "trustServicesCriteriaId", control.getTrustServicesCriteria() != null
                                ? control.getTrustServicesCriteria().getTrustServicesCriteriaId()
                                : null,
                        "isActive", control.getIsActive()
                )
        );
        return convertToDTO(control);
    }

    // UPDATE CONTROL
    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.CACHE_CONTROLS, CacheConfig.CACHE_CONTROL}, allEntries = true)
    public ControlDTO updateControl(Long id, ControlUpdateRequest request) {

        Control requestedControl = controlRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Control not found"));
        Control control = resolveEditableControl(requestedControl);

        String oldName = control.getControlStatement();
        String oldDescription = control.getControlDefinition();
        Boolean oldIsActive = control.getIsActive();
        Long oldPolicyId = control.getPolicy() != null ? control.getPolicy().getPolicyId() : null;
        Long oldTscId = control.getTrustServicesCriteria() != null
                ? control.getTrustServicesCriteria().getTrustServicesCriteriaId()
                : null;
        Long oldFamilyId = control.getControlFamilies() != null
                ? control.getControlFamilies().getControlFamilyId()
                : null;

        String email = SecurityUtils.getCurrentUserEmail();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        control.setUpdatedBy(user);

        Policy selectedPolicy = control.getPolicy();
        if (request.getPolicyId() != null) {
            selectedPolicy = policyRepository.findById(request.getPolicyId())
                    .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));
            if (!catalogScope.isPortalAdmin()) {
                catalogScope.requireCanUsePolicyForCustomControl(selectedPolicy);
            }
            control.setPolicy(selectedPolicy);
        }

        if (request.getTrustServicesCriteriaId() != null) {
            TrustServicesCriteria tsc =
                    trustServicesCriteriaRepository
                            .findById(request.getTrustServicesCriteriaId())
                            .orElseThrow(() -> new ResourceNotFoundException("Trust Services Criteria not found"));
            if (!catalogScope.isPortalAdmin()) {
                if (!catalogScope.canViewCriteria(tsc)) {
                    throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                            "You cannot associate this criterion with your custom control");
                }
            }
            control.setTrustServicesCriteria(tsc);
        }

        if (request.getControlFamilyId() != null) {
            ControlFamilies family =
                    controlFamiliesRepository
                            .findById(request.getControlFamilyId())
                            .orElseThrow(() -> new ResourceNotFoundException("Control Family not found"));
            if (!catalogScope.isPortalAdmin()) {
                if (!catalogScope.canViewFamily(family)) {
                    throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                            "You cannot associate this control family with your custom control");
                }
            }
            control.setControlFamilies(family);
        }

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

        if (request.getReasonForChange() != null && !request.getReasonForChange().trim().isEmpty())
            control.setStatusReason(request.getReasonForChange().trim());

        if (request.getEvidencePoints() != null) {
            replaceEvidencePoints(control, request.getEvidencePoints());
        }

        control = controlRepository.save(control);

        if (control.getSourceControl() == null) {
            controlsLibraryService.syncFromControl(control);
        }

        auditService.record(
                AuditConstants.ENTITY_CONTROL,
                control.getControlId(),
                catalogScope.currentOrganizationId(),
                AuditConstants.ACTION_UPDATE,
                request.getReasonForChange(),
                AuditService.values(
                        "controlStatement", oldName,
                        "controlDefinition", oldDescription,
                        "isActive", oldIsActive,
                        "policyId", oldPolicyId,
                        "trustServicesCriteriaId", oldTscId,
                        "controlFamilyId", oldFamilyId
                ),
                AuditService.values(
                        "controlStatement", control.getControlStatement(),
                        "controlDefinition", control.getControlDefinition(),
                        "isActive", control.getIsActive(),
                        "policyId", control.getPolicy() != null ? control.getPolicy().getPolicyId() : null,
                        "trustServicesCriteriaId", control.getTrustServicesCriteria() != null
                                ? control.getTrustServicesCriteria().getTrustServicesCriteriaId()
                                : null,
                        "controlFamilyId", control.getControlFamilies() != null
                                ? control.getControlFamilies().getControlFamilyId()
                                : null
                )
        );

        ControlDTO dto = convertToDTO(control);
        if (control.getControlCode() != null) {
            dto.setProjectNames(catalogScope.projectNamesByControlCodes(
                            java.util.Set.of(control.getControlCode()))
                    .getOrDefault(control.getControlCode(), List.of()));
        }
        return dto;
    }

    private Control resolveEditableControl(Control control) {
        if (catalogScope.isOrganizationAdmin()
                && !catalogScope.isPortalAdmin()
                && control.getOrganization() == null
                && control.getSourceControl() == null) {
            Long organizationId = catalogScope.currentOrganizationId();
            if (organizationId != null) {
                Optional<Control> existingCopy = controlRepository
                        .findBySourceControl_ControlIdAndOrganization_Id(
                                control.getControlId(), organizationId);
                if (existingCopy.isPresent()) {
                    Control copy = existingCopy.get();
                    if (Boolean.TRUE.equals(copy.getIsDeleted())) {
                        copy.setIsDeleted(false);
                        copy = controlRepository.save(copy);
                    }
                    return copy;
                }
            }
            if (catalogScope.canCreateOrganizationCopy(control)) {
                return createOrganizationCopy(control);
            }
        }
        catalogScope.requireManageControl(control);
        return control;
    }

    private Control createOrganizationCopy(Control source) {
        String email = SecurityUtils.getCurrentUserEmail();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (user.getOrganization() == null
                || !java.util.Objects.equals(
                catalogScope.currentOrganizationId(),
                user.getOrganization().getId())) {
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "Your account is not associated with this organization");
        }

        Control copy = new Control();
        copy.setPolicy(source.getPolicy());
        copy.setOrganization(user.getOrganization());
        copy.setSourceControl(source);
        copy.setTrustServicesCriteria(source.getTrustServicesCriteria());
        copy.setControlFamilies(source.getControlFamilies());
        copy.setControlCode(source.getControlCode());
        copy.setControlStatement(source.getControlStatement());
        copy.setControlDefinition(source.getControlDefinition());
        copy.setControlPurpose(source.getControlPurpose());
        copy.setKeyComponents(source.getKeyComponents());
        copy.setImplementation(source.getImplementation());
        copy.setFaq(source.getFaq());
        copy.setChecklist(source.getChecklist());
        copy.setPitfalls(source.getPitfalls());
        copy.setEvidenceExamples(source.getEvidenceExamples());
        copy.setRelationshipToOtherControls(source.getRelationshipToOtherControls());
        copy.setControlObjective(source.getControlObjective());
        copy.setIsActive(source.getIsActive());
        copy.setStatus(source.getStatus());
        copy.setStatusReason(source.getStatusReason());
        copy.setCreatedBy(user);
        copy.setUpdatedBy(user);
        copy = controlRepository.save(copy);
        auditService.record(
                AuditConstants.ENTITY_CONTROL,
                copy.getControlId(),
                user.getOrganization().getId(),
                AuditConstants.ACTION_CREATE,
                "Organization-specific copy of control " + source.getControlCode(),
                null,
                AuditService.values(
                        "controlCode", copy.getControlCode(),
                        "sourceControlId", source.getControlId(),
                        "organizationId", user.getOrganization().getId())
        );

        List<ControlEvidence> sourcePoints =
                controlEvidenceRepository.findByControlControlIdOrderByTypeAscSortOrderAsc(
                        source.getControlId());
        List<ControlEvidence> copiedPoints = new ArrayList<>(sourcePoints.size());
        for (ControlEvidence sourcePoint : sourcePoints) {
            ControlEvidence copiedPoint = new ControlEvidence();
            copiedPoint.setControl(copy);
            copiedPoint.setSourceEvidence(sourcePoint);
            copiedPoint.setType(sourcePoint.getType());
            copiedPoint.setDescription(sourcePoint.getDescription());
            copiedPoint.setSortOrder(sourcePoint.getSortOrder());
            copiedPoints.add(copiedPoint);
        }
        if (!copiedPoints.isEmpty()) {
            controlEvidenceRepository.saveAll(copiedPoints);
        }
        return copy;
    }

    /**
     * Updates control_evidence rows in place for all controls (portal, org-owned, and override copies)
     * so existing IDs referenced by evidence / evidence_files / source_evidence_id are preserved.
     */
    private void replaceEvidencePoints(
            Control control, List<ControlEvidenceItemRequest> requestedPoints
    ) {
        List<ControlEvidence> existingPoints =
                controlEvidenceRepository.findByControlControlIdOrderByTypeAscSortOrderAsc(
                        control.getControlId());

        List<ControlEvidenceItemRequest> validRequested = new ArrayList<>();
        for (ControlEvidenceItemRequest requested : requestedPoints) {
            if (requested == null
                    || requested.getDescription() == null
                    || requested.getDescription().trim().isEmpty()) {
                continue;
            }
            validRequested.add(requested);
        }

        java.util.Set<Long> retainedIds = new java.util.LinkedHashSet<>();
        ControlEvidence[] matched = new ControlEvidence[validRequested.size()];

        // Pass 1: exact match on (type, trimmed description)
        for (int i = 0; i < validRequested.size(); i++) {
            ControlEvidenceItemRequest requested = validRequested.get(i);
            ControlEvidence.EvidenceType type = parseEvidenceType(requested.getType());
            String description = requested.getDescription().trim();
            Optional<ControlEvidence> exactDesc = existingPoints.stream()
                    .filter(existing -> !retainedIds.contains(existing.getId()))
                    .filter(existing -> existing.getType() == type
                            && existing.getDescription() != null
                            && existing.getDescription().trim().equalsIgnoreCase(description))
                    .findFirst();
            if (exactDesc.isPresent()) {
                matched[i] = exactDesc.get();
                retainedIds.add(exactDesc.get().getId());
            }
        }

        // Pass 2: exact match on (type, sortOrder) for edited descriptions
        for (int i = 0; i < validRequested.size(); i++) {
            if (matched[i] != null) continue;
            ControlEvidenceItemRequest requested = validRequested.get(i);
            ControlEvidence.EvidenceType type = parseEvidenceType(requested.getType());
            int sortOrder = requested.getSortOrder() != null ? requested.getSortOrder() : i;
            Optional<ControlEvidence> exactSlot = existingPoints.stream()
                    .filter(existing -> !retainedIds.contains(existing.getId()))
                    .filter(existing -> existing.getType() == type
                            && java.util.Objects.equals(existing.getSortOrder(), sortOrder))
                    .findFirst();
            if (exactSlot.isPresent()) {
                matched[i] = exactSlot.get();
                retainedIds.add(exactSlot.get().getId());
            }
        }

        // Pass 3: match remaining by same type, then any remaining unretained row, else create new
        for (int i = 0; i < validRequested.size(); i++) {
            if (matched[i] != null) continue;
            ControlEvidence.EvidenceType type = parseEvidenceType(validRequested.get(i).getType());
            Optional<ControlEvidence> fallback = existingPoints.stream()
                    .filter(existing -> !retainedIds.contains(existing.getId()))
                    .filter(existing -> existing.getType() == type)
                    .findFirst()
                    .or(() -> existingPoints.stream()
                            .filter(existing -> !retainedIds.contains(existing.getId()))
                            .findFirst());
            ControlEvidence point = fallback.orElseGet(ControlEvidence::new);
            if (point.getId() != null) {
                retainedIds.add(point.getId());
            }
            matched[i] = point;
        }

        List<ControlEvidence> replacements = new ArrayList<>(validRequested.size());
        for (int i = 0; i < validRequested.size(); i++) {
            ControlEvidenceItemRequest requested = validRequested.get(i);
            ControlEvidence point = matched[i];
            point.setControl(control);
            point.setType(parseEvidenceType(requested.getType()));
            point.setDescription(requested.getDescription().trim());
            point.setSortOrder(requested.getSortOrder() != null ? requested.getSortOrder() : i);
            replacements.add(point);
        }

        List<ControlEvidence> removedPoints = existingPoints.stream()
                .filter(point -> !retainedIds.contains(point.getId()))
                .toList();
        if (!removedPoints.isEmpty()) {
            controlEvidenceRepository.deleteAll(removedPoints);
        }
        if (!replacements.isEmpty()) {
            controlEvidenceRepository.saveAll(replacements);
        }
    }

    // Control Filters
    @Transactional(readOnly = true)
    public List<ControlDTO> getControlsWithFilters(
            Long policyId,
            Long familyId,
            Long criteriaId,
            String status,
            Boolean isActive
    ) {

        ControlStatus enumStatus = status == null
                ? null
                : ControlStatus.valueOf(status.toUpperCase());

        return mapControls(catalogScope.visibleControls().stream()
                .filter(control -> policyId == null || (control.getPolicy() != null
                        && policyId.equals(control.getPolicy().getPolicyId())))
                .filter(control -> familyId == null || (control.getControlFamilies() != null
                        && familyId.equals(control.getControlFamilies().getControlFamilyId())))
                .filter(control -> criteriaId == null || (control.getTrustServicesCriteria() != null
                        && criteriaId.equals(control.getTrustServicesCriteria()
                        .getTrustServicesCriteriaId())))
                .filter(control -> enumStatus == null || enumStatus == control.getStatus())
                .filter(control -> isActive == null || isActive.equals(control.getIsActive()))
                .toList());
    }

    // DELETE
    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.CACHE_CONTROLS, CacheConfig.CACHE_CONTROL}, allEntries = true)
    public void deleteControl(Long id, String reason) {
        Control control = controlRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Control not found"));
        catalogScope.requireManageControl(control);

        String oldName = control.getControlStatement();
        String oldDescription = control.getControlDefinition();
        String oldStatus = String.valueOf(control.getIsActive());

        String email = SecurityUtils.getCurrentUserEmail();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (reason != null && !reason.trim().isEmpty()) {
            control.setStatusReason(reason.trim());
            controlRepository.saveAndFlush(control);
            log.info("Deleting control id={} code={}; reason: {}", id, control.getControlCode(), reason.trim());
        }
        auditService.record(
                AuditConstants.ENTITY_CONTROL,
                control.getControlId(),
                catalogScope.currentOrganizationId(),
                AuditConstants.ACTION_DELETE,
                reason,
                AuditService.values(
                        "controlStatement", oldName,
                        "controlDefinition", oldDescription,
                        "isActive", oldStatus
                ),
                null
        );
        if (control.getOrganization() != null) {
            control.setIsDeleted(true);
            controlRepository.save(control);
        } else {
            controlRepository.delete(control);
        }
    }

    // STATUS UPDATE
    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.CACHE_CONTROLS, CacheConfig.CACHE_CONTROL}, allEntries = true)
    public ControlDTO updateStatus(Long id, ControlStatusUpdateRequest request) {

        Control requestedControl = controlRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Control not found"));
        Control control = resolveEditableControl(requestedControl);

        String oldStatus = control.getStatus().name();

        if (request.getReason() == null || request.getReason().trim().isEmpty()) {
            throw new RuntimeException("Reason is required for status change");
        }

        control.setStatus(request.getStatus());
        control.setStatusReason(request.getReason());

        control = controlRepository.save(control);

        String email = SecurityUtils.getCurrentUserEmail();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        auditService.record(
                AuditConstants.ENTITY_CONTROL,
                control.getControlId(),
                catalogScope.currentOrganizationId(),
                AuditConstants.ACTION_STATUS_CHANGE,
                request.getReason(),
                AuditService.values("status", oldStatus),
                AuditService.values("status", control.getStatus().name())
        );

        return convertToDTO(control);
    }

    // CSV UPLOAD
    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.CACHE_CONTROLS, CacheConfig.CACHE_CONTROL}, allEntries = true)
    public List<ControlDTO> uploadControlsFromCSV(
            MultipartFile file,
            Long policyId) {
        catalogScope.requirePortalAdmin();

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

                    if (controlRepository.existsByControlCodeAndSourceControlIsNull(code))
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
                    controlsLibraryService.syncFromControl(saved);
                    auditService.record(
                            AuditConstants.ENTITY_CONTROL,
                            saved.getControlId(),
                            null,
                            AuditConstants.ACTION_CREATE,
                            "Imported from CSV",
                            null,
                            AuditService.values(
                                    "controlCode", saved.getControlCode(),
                                    "controlStatement", saved.getControlStatement(),
                                    "policyId", policy.getPolicyId(),
                                    "controlFamilyId", family.getControlFamilyId(),
                                    "trustServicesCriteriaId", tsc.getTrustServicesCriteriaId()
                            )
                    );

                    successList.add(convertToDTO(saved));

                } catch (Exception ex) {
                    if (ex instanceof AuditLogWriteException auditFailure) {
                        throw auditFailure;
                    }
                    errorList.add(
                            "Row " + rowNumber + ": " + ex.getMessage()
                    );
                }
            }
        } catch (Exception ex) {
            throw new ResourceNotFoundException("CSV upload failed:" + ex.getMessage());
        }

        if (successList.isEmpty()) {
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
        return convertToDTO(control, includeEvidence, null, null);
    }

    private ControlDTO convertToDTO(Control control, boolean includeEvidence, Long evidencePointCount, Long evidencePointsWithFileCount) {
        ControlDTO dto = new ControlDTO();

        dto.setId(control.getControlId());
        dto.setControlCode(control.getControlCode());
        dto.setControlStatement(control.getControlStatement());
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
            dto.setEvidencePointCount(evidenceList.size());
            long withFile = evidenceList.stream()
                    .filter(ev -> !evidenceFileRepository
                            .findByControlEvidenceIdOrderByCreatedAtDesc(ev.getId())
                            .isEmpty())
                    .count();
            dto.setEvidencePointsWithFileCount((int) withFile);
        } else {
            dto.setEvidencePoints(List.of());
            dto.setEvidencePointCount(evidencePointCount != null ? evidencePointCount.intValue() : null);
            dto.setEvidencePointsWithFileCount(evidencePointsWithFileCount != null ? evidencePointsWithFileCount.intValue() : null);
        }
        dto.setStatus(
                control.getStatus() != null ?
                        control.getStatus().name() : null
        );
        dto.setStatusReason(control.getStatusReason());
        dto.setIsActive(control.getIsActive());
        dto.setCreatedByUserId(control.getCreatedBy() != null
                ? control.getCreatedBy().getUserId() : null);
        dto.setCreatedByOrganizationId(control.getCreatedBy() != null
                && control.getCreatedBy().getOrganization() != null
                ? control.getCreatedBy().getOrganization().getId() : null);
        dto.setOrganizationId(control.getOrganization() != null
                ? control.getOrganization().getId() : null);
        dto.setSourceControlId(control.getSourceControl() != null
                ? control.getSourceControl().getControlId() : null);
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

    /**
     * Attach a file to an evidence point. Evidence must belong to the given control. Stores in evidence_files and syncs control_evidence.attachment_file_key.
     */
    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.CACHE_CONTROLS, CacheConfig.CACHE_CONTROL}, allEntries = true)
    public void attachEvidenceFile(Long controlId, Long evidenceId, MultipartFile file, String comment) throws IOException {
        requireControlManagementAccess(controlId);
        if (comment == null || comment.trim().isEmpty()) {
            throw new RuntimeException("Comment is required for evidence upload");
        }

        log.info("attachEvidenceFile: request received controlId={} evidenceId={} originalFilename={} contentType={} size={}",
                controlId, evidenceId,
                file != null ? file.getOriginalFilename() : null,
                file != null ? file.getContentType() : null,
                file != null ? file.getSize() : null);

        ControlEvidence evidence = controlEvidenceRepository.findById(evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence not found"));
        if (evidence.getControl() == null || !evidence.getControl().getControlId().equals(controlId))
            throw new ResourceNotFoundException("Evidence does not belong to this control");
        try {
            String path = fileStorageService.saveEvidenceFile(file, controlId, evidenceId);
            EvidenceFile evidenceFile = new EvidenceFile();
            evidenceFile.setControlEvidence(evidence);
            evidenceFile.setStorageKey(path);
            evidenceFile.setFileName(file.getOriginalFilename());
            evidenceFile.setContentType(file.getContentType());
            evidenceFile.setComment(comment.trim());
            evidenceFile.setCreatedAt(java.time.OffsetDateTime.now());
            evidenceFileRepository.save(evidenceFile);
            evidence.setAttachmentFileKey(path);
            controlEvidenceRepository.save(evidence);
            try {
                auditService.record(
                        AuditConstants.ENTITY_EVIDENCE_FILE,
                        evidenceFile.getId(),
                        catalogScope.currentOrganizationId(),
                        AuditConstants.ACTION_UPLOAD,
                        comment.trim(),
                        null,
                        AuditService.values(
                                "controlId", controlId,
                                "evidencePointId", evidenceId,
                                "fileName", evidenceFile.getFileName(),
                                "contentType", evidenceFile.getContentType(),
                                "sizeBytes", file.getSize()
                        )
                );
            } catch (AuditLogWriteException auditFailure) {
                fileStorageService.deleteEvidenceFile(path);
                throw auditFailure;
            }
            log.info("attachEvidenceFile: success controlId={} evidenceId={} storageKey={}", controlId, evidenceId, path);
        } catch (Exception ex) {
            log.error("attachEvidenceFile: failed for controlId={} evidenceId={} - {}", controlId, evidenceId, ex.getMessage(), ex);
            if (ex instanceof IOException) {
                throw (IOException) ex;
            }
            if (ex instanceof RuntimeException) {
                throw (RuntimeException) ex;
            }
            throw new IOException("Failed to attach evidence file", ex);
        }
    }

    /**
     * Clear the attachment from an evidence point. Deletes files from Supabase Storage or local disk, then removes evidence_files rows and clears control_evidence.attachment_file_key.
     */
    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.CACHE_CONTROLS, CacheConfig.CACHE_CONTROL}, allEntries = true)
    public void clearEvidenceAttachment(Long controlId, Long evidenceId) {
        requireControlManagementAccess(controlId);
        ControlEvidence evidence = controlEvidenceRepository.findById(evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence not found"));
        if (evidence.getControl() == null || !evidence.getControl().getControlId().equals(controlId))
            throw new ResourceNotFoundException("Evidence does not belong to this control");
        List<EvidenceFile> files = evidenceFileRepository.findByControlEvidenceIdOrderByCreatedAtDesc(evidenceId);
        for (EvidenceFile file : files) {
            auditService.record(
                    AuditConstants.ENTITY_EVIDENCE_FILE,
                    file.getId(),
                    catalogScope.currentOrganizationId(),
                    AuditConstants.ACTION_DELETE,
                    "Evidence attachment cleared",
                    AuditService.values(
                            "fileName", file.getFileName(),
                            "contentType", file.getContentType()
                    ),
                    null
            );
        }
        for (EvidenceFile f : files) {
            if (f.getStorageKey() != null && !f.getStorageKey().trim().isEmpty())
                fileStorageService.deleteEvidenceFile(f.getStorageKey());
        }
        evidenceFileRepository.deleteByControlEvidenceId(evidenceId);
        evidence.setAttachmentFileKey(null);
        controlEvidenceRepository.save(evidence);
        log.info("Cleared attachment for evidence id={} control id={} (deleted {} file(s) from storage)", evidenceId, controlId, files.size());
    }

    /**
     * Return the attachment file path/key for an evidence point, if any (for serving the file). Prefers evidence_files, then control_evidence.attachment_file_key.
     */
    @Transactional(readOnly = true)
    public Optional<String> getEvidenceAttachmentPath(Long controlId, Long evidenceId) {
        requireControlEvidenceFileAccess(controlId);
        Optional<ControlEvidence> evidenceOpt = controlEvidenceRepository.findById(evidenceId)
                .filter(e -> e.getControl() != null && e.getControl().getControlId().equals(controlId));
        if (evidenceOpt.isEmpty()) return Optional.empty();
        Optional<EvidenceFile> fileOpt = evidenceFileRepository.findTopByControlEvidenceIdOrderByCreatedAtDesc(evidenceId);
        if (fileOpt.isPresent() && fileOpt.get().getStorageKey() != null && !fileOpt.get().getStorageKey().trim().isEmpty())
            return Optional.of(fileOpt.get().getStorageKey());
        ControlEvidence e = evidenceOpt.get();
        String legacy = e.getAttachmentFileKey();
        return (legacy != null && !legacy.trim().isEmpty()) ? Optional.of(legacy) : Optional.empty();
    }

    /**
     * Return the content type for the evidence attachment, if known (for Content-Type header when serving the file).
     */
    @Transactional(readOnly = true)
    public Optional<String> getEvidenceFileContentType(Long controlId, Long evidenceId) {
        requireControlEvidenceFileAccess(controlId);
        Optional<ControlEvidence> evidenceOpt = controlEvidenceRepository.findById(evidenceId)
                .filter(e -> e.getControl() != null && e.getControl().getControlId().equals(controlId));
        if (evidenceOpt.isEmpty()) return Optional.empty();
        return evidenceFileRepository.findTopByControlEvidenceIdOrderByCreatedAtDesc(evidenceId)
                .map(EvidenceFile::getContentType)
                .filter(ct -> ct != null && !ct.trim().isEmpty());
    }

    /**
     * Load evidence file as Resource by key (local path or Supabase object path).
     */
    public Resource getEvidenceFileResource(String key) throws IOException {
        return fileStorageService.getEvidenceFileResource(key);
    }

    private ControlEvidenceDTO toEvidenceDTO(ControlEvidence e, Long controlId) {
        ControlEvidenceDTO dto = new ControlEvidenceDTO();
        dto.setId(e.getId());
        dto.setControlId(controlId);
        dto.setType(e.getType() != null ? e.getType().name() : null);
        dto.setDescription(e.getDescription());
        dto.setSortOrder(e.getSortOrder());
        boolean canReadCatalogAttachments = catalogScope.isPortalAdmin()
                || catalogScope.canManageControl(e.getControl());
        dto.setAttachmentFileKey(
                canReadCatalogAttachments ? e.getAttachmentFileKey() : null);
        List<EvidenceFile> files = canReadCatalogAttachments
                ? evidenceFileRepository.findByControlEvidenceIdOrderByCreatedAtDesc(e.getId())
                : List.of();
        if (canReadCatalogAttachments) {
            evidenceFileRepository.findTopByControlEvidenceIdOrderByCreatedAtDesc(e.getId())
                    .map(EvidenceFile::getCreatedAt)
                    .ifPresent(dto::setAttachmentCreatedAt);
        }
        dto.setAttachments(files.stream()
                .map(f -> new EvidenceFileItemDTO(f.getId(), f.getFileName(), f.getStorageKey(), f.getContentType(), f.getComment(), f.getCreatedAt()))
                .collect(Collectors.toList()));
        return dto;
    }

    /**
     * Delete a single evidence file by id. Verifies it belongs to the given control and evidence.
     */
    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.CACHE_CONTROLS, CacheConfig.CACHE_CONTROL}, allEntries = true)
    public void deleteEvidenceFile(Long controlId, Long evidenceId, Long fileId) {
        requireControlManagementAccess(controlId);
        ControlEvidence evidence = controlEvidenceRepository.findById(evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence not found"));
        if (evidence.getControl() == null || !evidence.getControl().getControlId().equals(controlId))
            throw new ResourceNotFoundException("Evidence does not belong to this control");
        EvidenceFile file = evidenceFileRepository.findByIdAndControlEvidenceId(fileId, evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence file not found"));
        auditService.record(
                AuditConstants.ENTITY_EVIDENCE_FILE,
                file.getId(),
                catalogScope.currentOrganizationId(),
                AuditConstants.ACTION_DELETE,
                "Evidence file deleted",
                AuditService.values(
                        "fileName", file.getFileName(),
                        "contentType", file.getContentType()
                ),
                null
        );
        if (file.getStorageKey() != null && !file.getStorageKey().trim().isEmpty())
            fileStorageService.deleteEvidenceFile(file.getStorageKey());
        evidenceFileRepository.delete(file);
        if (file.getStorageKey() != null && file.getStorageKey().equals(evidence.getAttachmentFileKey())) {
            evidenceFileRepository.findTopByControlEvidenceIdOrderByCreatedAtDesc(evidenceId)
                    .map(EvidenceFile::getStorageKey)
                    .ifPresentOrElse(evidence::setAttachmentFileKey, () -> evidence.setAttachmentFileKey(null));
            controlEvidenceRepository.save(evidence);
        }
        log.info("Deleted evidence file id={} for evidence id={} control id={}", fileId, evidenceId, controlId);
    }

    /**
     * Get storage key and content type for a specific evidence file by id (for download).
     */
    @Transactional(readOnly = true)
    public Optional<EvidenceFile> getEvidenceFileById(Long controlId, Long evidenceId, Long fileId) {
        requireControlEvidenceFileAccess(controlId);
        Optional<ControlEvidence> evidenceOpt = controlEvidenceRepository.findById(evidenceId)
                .filter(e -> e.getControl() != null && e.getControl().getControlId().equals(controlId));
        if (evidenceOpt.isEmpty()) return Optional.empty();
        return evidenceFileRepository.findByIdAndControlEvidenceId(fileId, evidenceId);
    }

    private void requireControlEvidenceFileAccess(Long controlId) {
        Control control = controlRepository.findByIdWithAssociations(controlId)
                .orElseThrow(() -> new ResourceNotFoundException("Control not found"));
        if (!catalogScope.canManageControl(control)) {
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "You cannot access evidence files for this control");
        }
    }

    private void requireControlManagementAccess(Long controlId) {
        Control control = controlRepository.findByIdWithAssociations(controlId)
                .orElseThrow(() -> new ResourceNotFoundException("Control not found"));
        catalogScope.requireManageControl(control);
    }
}