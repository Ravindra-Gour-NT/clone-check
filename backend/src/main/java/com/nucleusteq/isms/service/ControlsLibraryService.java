package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.template.ControlSummaryDto;
import com.nucleusteq.isms.model.Control;
import com.nucleusteq.isms.model.ControlsLibrary;
import com.nucleusteq.isms.repository.ControlsLibraryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Read access to the global controls catalog ({@code controls_library} rows with no organization),
 * which is what project templates are built from.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ControlsLibraryService {

    /** MVP-1 controls are organised under SOC 2 Trust Services Criteria (same rule as V11). */
    static final String MVP1_FRAMEWORK = "SOC2";

    private final ControlsLibraryRepository controlsLibraryRepository;

    /**
     * Keeps the global catalog in step with an MVP-1 control (matched on code, which is immutable).
     * Existing library rows are updated, never deleted: allotted projects reference them.
     * Inactive controls that are not yet in the library are not added (same rule as V11).
     */
    @Transactional
    public void syncFromControl(Control control) {
        ControlsLibrary entry = controlsLibraryRepository.findByCode(control.getControlCode()).orElse(null);
        if (entry == null) {
            if (!Boolean.TRUE.equals(control.getIsActive())) {
                return;
            }
            entry = ControlsLibrary.builder()
                    .code(control.getControlCode())
                    .framework(MVP1_FRAMEWORK)
                    .build();
        } else if (entry.getOrganization() != null) {
            log.warn("Control code {} belongs to an org-specific library control; not synced", control.getControlCode());
            return;
        }

        String statement = control.getControlStatement();
        entry.setName(truncate(statement, 255));
        entry.setDescription(control.getControlDefinition() != null ? control.getControlDefinition() : statement);
        entry.setCategory(control.getControlFamilies() != null ? truncate(control.getControlFamilies().getName(), 100) : null);
        entry.setPolicy(control.getPolicy());
        controlsLibraryRepository.save(entry);
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    @Transactional(readOnly = true)
    public List<ControlSummaryDto> listGlobal(String framework) {
        List<ControlsLibrary> controls = (framework == null || framework.isBlank())
                ? controlsLibraryRepository.findByOrganizationIsNullOrderByCodeAsc()
                : controlsLibraryRepository.findByOrganizationIsNullAndFrameworkIgnoreCaseOrderByCodeAsc(framework.trim());
        return controls.stream().map(ControlSummaryDto::from).collect(Collectors.toList());
    }

    /**
     * Loads the given global catalog controls, failing if any id is unknown or org-specific,
     * so a template is never silently saved with fewer controls than requested.
     *
     * @throws IllegalArgumentException (HTTP 400) listing the invalid ids
     */
    @Transactional(readOnly = true)
    public List<ControlsLibrary> resolveGlobalControls(Collection<Long> ids) {
        Set<Long> requested = new LinkedHashSet<>(ids);
        if (requested.isEmpty()) {
            return List.of();
        }

        List<ControlsLibrary> found = controlsLibraryRepository.findAllById(requested).stream()
                .filter(control -> control.getOrganization() == null)
                .collect(Collectors.toList());

        if (found.size() != requested.size()) {
            Set<Long> foundIds = found.stream().map(ControlsLibrary::getId).collect(Collectors.toSet());
            List<Long> invalid = requested.stream().filter(id -> !foundIds.contains(id)).collect(Collectors.toList());
            log.warn("Rejected template controls not in global catalog: {}", invalid);
            throw new IllegalArgumentException("Controls not found in the controls library: " + invalid);
        }
        return found;
    }
}
