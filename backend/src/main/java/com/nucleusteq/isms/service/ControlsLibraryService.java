package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.template.ControlSummaryDto;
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

    private final ControlsLibraryRepository controlsLibraryRepository;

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
