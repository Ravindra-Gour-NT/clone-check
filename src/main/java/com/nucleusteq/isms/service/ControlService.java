package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.ControlDTO;
import com.nucleusteq.isms.dto.ControlCreateRequest;
import com.nucleusteq.isms.dto.ControlStatusUpdateRequest;
import com.nucleusteq.isms.dto.ControlUpdateRequest;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.*;
import com.nucleusteq.isms.model.Control.ControlStatus;
import com.nucleusteq.isms.repository.*;
import com.opencsv.CSVReader;
import com.nucleusteq.isms.utils.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ControlService {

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

    // GET ALL CONTROLS
    @Transactional(readOnly = true)
    public List<ControlDTO> getAllControls(
    ) {

        List<Control> controls;


        return controlRepository.findAll()
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());

    }

    // GET CONTROLS BY POLICY
    @Transactional(readOnly = true)
    public List<ControlDTO> getControlsByPolicy(Long policyId) {

        return controlRepository.findByPolicyPolicyId(policyId)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());

    }

    @Transactional(readOnly = true)
    public List<ControlDTO> searchControls(String keyword) {

        return controlRepository
                .searchControls(keyword)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());

    }

    @Transactional(readOnly = true)
    public List<ControlDTO> getExternalAuditQueue() {

        return controlRepository
                .findByStatus(ControlStatus.APPROVED)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());

    }

    // GET BY ID
    @Transactional(readOnly = true)
    public ControlDTO getControlById(Long id) {

        Control control = controlRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Control not found"));

        return convertToDTO(control);

    }

    // CREATE CONTROL
    @Transactional
    public ControlDTO createControl(ControlCreateRequest request) {

        if (request.getControlCode() == null || request.getControlCode().isEmpty())
            throw new ResourceNotFoundException("Control code required");

        if (request.getControlStatement() == null || request.getControlStatement().isEmpty())
            throw new ResourceNotFoundException("Control statement required");

        if (controlRepository.findByControlCode(request.getControlCode()).isPresent())
            throw new ResourceNotFoundException("Control code already exists");


        Policy policy = policyRepository.findById(request.getPolicyId())
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));

        ControlFamilies family = controlFamiliesRepository.findById(request.getControlFamilyId())
                .orElseThrow(() -> new ResourceNotFoundException("Control family not found"));

        String email = SecurityUtils.getCurrentUserEmail();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Control control = new Control();

        control.setPolicy(policy);
        control.setControlFamilies(family);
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

        return convertToDTO(control);

    }

    // UPDATE CONTROL
    @Transactional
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

        if (request.getIsActive() != null)
            control.setIsActive(request.getIsActive());


        control = controlRepository.save(control);
        return convertToDTO(control);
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

        List<Control> controls = controlRepository.findAll();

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
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    // DELETE
    @Transactional
    public void deleteControl(Long id) {

        Control control = controlRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Control not found"));

        controlRepository.delete(control);
    }

    // STATUS UPDATE
    @Transactional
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

    // CONVERT TO DTO
    private ControlDTO convertToDTO(Control control) {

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
}