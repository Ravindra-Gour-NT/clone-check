package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.ControlDTO;
import com.nucleusteq.isms.dto.ControlCreateRequest;
import com.nucleusteq.isms.dto.ControlUpdateRequest;
import com.nucleusteq.isms.model.*;
import com.nucleusteq.isms.repository.*;
import com.opencsv.CSVReader;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import com.nucleusteq.isms.model.Control.ControlStatus;

import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ControlService {

    @Autowired
    private ControlRepository controlRepository;

    @Autowired
    private FrameworkRepository frameworkRepository;

    @Autowired
    private TrustServicesCriteriaRepository trustServicesCriteriaRepository;

    @Autowired
    private ControlGroupRepository controlGroupRepository;

    @Transactional(readOnly = true)
    public List<ControlDTO> getAllControls() {
        return controlRepository.findAll().stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }
    @Transactional(readOnly = true)
    public List<ControlDTO> getControlsByFramework(Long frameworkId) {
        return controlRepository.findActiveControlsByFramework(frameworkId).stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }
    @Transactional(readOnly = true)
    public ControlDTO getControlById(Long id) {
        Control control = controlRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Control not found"));
        return convertToDTO(control);
    }

    @Transactional
    public ControlDTO createControl(ControlCreateRequest request) {
        if (request.getControlCode() == null || request.getControlCode().isEmpty())
            throw new RuntimeException("Control code required");

        if (request.getControlStatement() == null || request.getControlStatement().isEmpty())
            throw new RuntimeException("Control statement required");

        if(controlRepository.findByControlCode(request.getControlCode()).isPresent())
            throw new RuntimeException("Control code already exists");
            
        Framework framework = frameworkRepository.findById(request.getFrameworkId())
                .orElseThrow(() -> new RuntimeException("Framework not found"));

        Control control = new Control();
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
        control.setFramework(framework);

        if (request.getTrustServicesCriteriaId() != null) {
            TrustServicesCriteria tsc = trustServicesCriteriaRepository.findById(request.getTrustServicesCriteriaId())
                    .orElseThrow(() -> new RuntimeException("Trust Services Criteria not found"));
            control.setTrustServicesCriteria(tsc);
        }

        if (request.getControlGroupId() != null) {
            ControlGroup group = controlGroupRepository.findById(request.getControlGroupId())
                    .orElseThrow(() -> new RuntimeException("Control Group not found"));
            control.setControlGroup(group);
        }

        control = controlRepository.save(control);
        return convertToDTO(control);
    }

    @Transactional
    public ControlDTO updateControl(Long id, ControlUpdateRequest request) {
        Control control = controlRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Control not found"));

        if (request.getTrustServicesCriteriaId() != null) {

            TrustServicesCriteria tsc =
                trustServicesCriteriaRepository.findById(
                    request.getTrustServicesCriteriaId())
                .orElseThrow(() -> new RuntimeException("TrustServicesCriteria not found"));

            control.setTrustServicesCriteria(tsc);
        }

        if (request.getControlGroupId() != null) {

            ControlGroup group =
                controlGroupRepository.findById(
                    request.getControlGroupId())
                .orElseThrow(() -> new RuntimeException("ControlGroup not found"));

            control.setControlGroup(group);
        }

        if (request.getControlObjective() != null) {
            control.setControlObjective(request.getControlObjective());
        }
        if (request.getControlStatement() != null) {
            control.setControlStatement(request.getControlStatement());
        }
        if (request.getControlDefinition() != null) {
            control.setControlDefinition(request.getControlDefinition());
        }
        if (request.getControlPurpose() != null) {
            control.setControlPurpose(request.getControlPurpose());
        }
        if (request.getKeyComponents() != null) {
            control.setKeyComponents(request.getKeyComponents());
        }
        if (request.getImplementation() != null) {
            control.setImplementation(request.getImplementation());
        }
        if (request.getFaq() != null) {
            control.setFaq(request.getFaq());
        }
        if (request.getChecklist() != null) {
            control.setChecklist(request.getChecklist());
        }
        if (request.getPitfalls() != null) {
            control.setPitfalls(request.getPitfalls());
        }
        if (request.getIsActive() != null) {
            control.setIsActive(request.getIsActive());
        }

        control = controlRepository.save(control);
        return convertToDTO(control);
    }

    @Transactional
    public void deleteControl(Long id) {
        controlRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<ControlDTO> searchControls(String keyword) {
        return controlRepository.searchControls(keyword).stream()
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
    @Transactional
    public ControlDTO updateStatus(Long id, ControlStatus status) {

        Control control = controlRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Control not found"));

        control.setStatus(status);

        return convertToDTO(controlRepository.save(control));
    }


    @Transactional
    public List<ControlDTO> uploadControlsFromCSV(MultipartFile file, Long frameworkId) {

        Framework framework = frameworkRepository.findById(frameworkId)
                .orElseThrow(() -> new RuntimeException("Framework not found"));

        List<ControlDTO> successList = new ArrayList<>();

        try (CSVReader reader = new CSVReader(new InputStreamReader(file.getInputStream()))) {

            String[] row;
            boolean isHeader = true;

            while ((row = reader.readNext()) != null) {

                if (isHeader) {
                    isHeader = false;
                    continue;
                }

                try {

                    if(row.length < 2)
                        throw new RuntimeException("Invalid CSV format");

                    String code = row[0] != null ? row[0].trim() : "";
                    String statement = row[1] != null ? row[1].trim() : "";

                    if (code.isEmpty() || statement.isEmpty())
                        throw new RuntimeException("Code or Statement empty");

                    if (controlRepository.findByControlCode(code).isPresent())
                        throw new RuntimeException("Duplicate control code");

                    Control control = new Control();
                    control.setControlCode(code);
                    control.setControlStatement(statement);
                    control.setFramework(framework);
                    control.setIsActive(true);

                    Control saved = controlRepository.save(control);

                    successList.add(convertToDTO(saved));

                } catch (Exception ex) {

                    System.out.println("Skipped row: " + ex.getMessage());

                }
            }

        } catch (Exception ex) {

            throw new RuntimeException("CSV processing failed");

        }

        return successList;
    }


    private ControlDTO convertToDTO(Control control) {

        ControlDTO dto = new ControlDTO();

        dto.setId(control.getId());
        dto.setControlCode(control.getControlCode());
        dto.setControlObjective(control.getControlObjective());
        dto.setControlStatement(control.getControlStatement());
        dto.setControlDefinition(control.getControlDefinition());
        dto.setControlPurpose(control.getControlPurpose());
        dto.setKeyComponents(control.getKeyComponents());
        dto.setImplementation(control.getImplementation());
        dto.setFaq(control.getFaq());
        dto.setChecklist(control.getChecklist());
        dto.setPitfalls(control.getPitfalls());
        dto.setIsActive(control.getIsActive());
        dto.setCreatedAt(control.getCreatedAt());
        dto.setUpdatedAt(control.getUpdatedAt());

        dto.setUpdatedAt(control.getUpdatedAt());

        if (control.getStatus() != null) {
            dto.setStatus(control.getStatus().name());
        }
        // Framework
        if (control.getFramework() != null) {

            dto.setFrameworkId(
                control.getFramework().getFrameworkId()
            );

            dto.setFrameworkName(
                control.getFramework().getName()
            );
        }

        // Trust Criteria
        if (control.getTrustServicesCriteria() != null) {

            dto.setTrustServicesCriteriaId(
                control.getTrustServicesCriteria().getTrustServicesCriteriaId()
            );

            dto.setTrustServicesCriteriaName(
                control.getTrustServicesCriteria().getName()
            );
        }

        // Control Group
        if (control.getControlGroup() != null) {

            dto.setControlGroupId(
                control.getControlGroup().getControlGroupId()
            );

            dto.setControlGroupName(
                control.getControlGroup().getName()
            );
        }

        // ADD THIS PART (VERY IMPORTANT)

        if (control.getAssignedDepartment() != null) {

            dto.setAssignedDepartmentId(
                control.getAssignedDepartment().getId()
            );

            dto.setAssignedDepartmentName(
                control.getAssignedDepartment().getName()
            );
        }

        if (control.getAssignedTo() != null) {

            dto.setAssignedToUserId(
                control.getAssignedTo().getId()
            );

            dto.setAssignedToUserName(
                control.getAssignedTo().getFirstName()
                + " " +
                control.getAssignedTo().getLastName()
            );
        }

        return dto;
    }

}