package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.template.ProjectTemplateRequest;
import com.nucleusteq.isms.exceptionhandler.DuplicateResourceException;
import com.nucleusteq.isms.model.ControlsLibrary;
import com.nucleusteq.isms.model.ProjectTemplate;
import com.nucleusteq.isms.model.TemplateControl;
import com.nucleusteq.isms.dto.template.ProjectTemplateDetailResponse;
import com.nucleusteq.isms.repository.ProjectTemplateRepository;
import com.nucleusteq.isms.repository.TemplateControlRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectTemplateServiceTest {

    @Mock
    private ProjectTemplateRepository templateRepository;
    @Mock
    private TemplateControlRepository templateControlRepository;
    @Mock
    private ControlsLibraryService controlsLibraryService;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private ProjectTemplateService templateService;

    @Test
    void updateKeepsExistingControlLinksAndAddsOnlyNewLinks() {
        ControlsLibrary retainedControl = control(1L);
        ControlsLibrary removedControl = control(2L);
        ControlsLibrary addedControl = control(3L);
        TemplateControl retainedLink = link(retainedControl);
        TemplateControl removedLink = link(removedControl);
        ProjectTemplate template = ProjectTemplate.builder()
                .id(35L)
                .name("Template")
                .framework("SOC2")
                .version("1.0")
                .templateControls(new ArrayList<>(List.of(retainedLink, removedLink)))
                .build();
        ProjectTemplateRequest request = ProjectTemplateRequest.builder()
                .name("Template")
                .framework("SOC2")
                .version("1.0")
                .description("Template description")
                .controlLibraryIds(List.of(1L, 3L, 3L))
                .build();

        when(templateRepository.findById(35L)).thenReturn(Optional.of(template));
        when(controlsLibraryService.resolveGlobalControls(List.of(3L)))
                .thenReturn(List.of(addedControl));
        when(templateRepository.save(template)).thenReturn(template);

        templateService.update(35L, request);

        assertEquals(2, template.getTemplateControls().size());
        assertSame(retainedLink, template.getTemplateControls().get(0));
        assertEquals(3L, template.getTemplateControls().get(1).getControlLibrary().getId());
        verify(controlsLibraryService).resolveGlobalControls(List.of(3L));
    }

    @Test
    void createLinksSelectedLibraryControls() {
        ProjectTemplateRequest request = ProjectTemplateRequest.builder()
                .name("SOC2 Base")
                .framework("soc2")
                .version("1.0")
                .description("  Annual SOC 2 audit  ")
                .controlLibraryIds(List.of(1L, 3L))
                .build();
        when(templateRepository.existsByNameIgnoreCaseAndVersion("SOC2 Base", "1.0")).thenReturn(false);
        when(controlsLibraryService.resolveGlobalControls(List.of(1L, 3L)))
                .thenReturn(List.of(control(1L), control(3L)));
        when(templateRepository.save(any(ProjectTemplate.class))).thenAnswer(inv -> inv.getArgument(0));

        ProjectTemplateDetailResponse response = templateService.create(request);

        assertEquals(2, response.getControlCount());
        assertEquals("SOC2", response.getFramework());
        assertEquals("1.0", response.getVersion());
        assertEquals("CONTROL-3", response.getControls().get(1).getCode());
        assertEquals("Annual SOC 2 audit", response.getDescription());
    }

    @Test
    void createRejectsDuplicateNameAndVersion() {
        ProjectTemplateRequest request = ProjectTemplateRequest.builder()
                .name("SOC2 Base")
                .framework("SOC2")
                .version("1.0")
                .description("Annual SOC 2 audit")
                .controlLibraryIds(List.of(1L))
                .build();
        when(templateRepository.existsByNameIgnoreCaseAndVersion("SOC2 Base", "1.0"))
                .thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> templateService.create(request));
        verify(templateRepository, never()).save(any());
        verify(controlsLibraryService, never()).resolveGlobalControls(any());
    }

    @Test
    void createAllowsSameNameWithDifferentVersion() {
        ProjectTemplateRequest request = ProjectTemplateRequest.builder()
                .name("SOC2 Base")
                .framework("SOC2")
                .version("2.0")
                .description("Updated SOC 2 audit")
                .controlLibraryIds(List.of(1L))
                .build();
        when(templateRepository.existsByNameIgnoreCaseAndVersion("SOC2 Base", "2.0"))
                .thenReturn(false);
        when(controlsLibraryService.resolveGlobalControls(List.of(1L)))
                .thenReturn(List.of(control(1L)));
        when(templateRepository.save(any(ProjectTemplate.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ProjectTemplateDetailResponse response = templateService.create(request);

        assertEquals("2.0", response.getVersion());
        verify(templateRepository).existsByNameIgnoreCaseAndVersion("SOC2 Base", "2.0");
    }

    @Test
    void updateRejectsDuplicateNameAndVersion() {
        ProjectTemplate template = ProjectTemplate.builder()
                .id(35L)
                .name("Template")
                .framework("SOC2")
                .version("1.0")
                .templateControls(new ArrayList<>())
                .build();
        ProjectTemplateRequest request = ProjectTemplateRequest.builder()
                .name("SOC2 Base")
                .framework("SOC2")
                .version("1.0")
                .description("Annual SOC 2 audit")
                .controlLibraryIds(List.of(1L))
                .build();
        when(templateRepository.findById(35L)).thenReturn(Optional.of(template));
        when(templateRepository.existsByNameIgnoreCaseAndVersionAndIdNot("SOC2 Base", "1.0", 35L))
                .thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> templateService.update(35L, request));
        verify(templateRepository, never()).save(any());
    }

    @Test
    void createFailsAndSavesNothingWhenControlsAreUnknown() {
        ProjectTemplateRequest request = ProjectTemplateRequest.builder()
                .name("Bad")
                .framework("SOC2")
                .controlLibraryIds(List.of(999L))
                .build();
        when(controlsLibraryService.resolveGlobalControls(List.of(999L)))
                .thenThrow(new IllegalArgumentException("Controls not found in the controls library: [999]"));

        assertThrows(IllegalArgumentException.class, () -> templateService.create(request));
        verify(templateRepository, never()).save(any());
    }

    @Test
    void listAllCombinesFrameworkAndActiveFilters() {
        ProjectTemplate active = ProjectTemplate.builder().id(1L).name("A").framework("SOC2")
                .templateControls(new ArrayList<>()).build();
        when(templateRepository.findByFrameworkIgnoreCaseAndIsActiveTrue("SOC2")).thenReturn(List.of(active));

        assertEquals(1, templateService.listAll(" SOC2 ", true).size());
        verify(templateRepository, never()).findByFrameworkIgnoreCase(any());
    }

    @Test
    void listAllUsesGroupedControlCountsInsteadOfLoadingEachTemplateCollection() {
        ProjectTemplate first = ProjectTemplate.builder().id(1L).name("A").build();
        ProjectTemplate second = ProjectTemplate.builder().id(2L).name("B").build();
        when(templateRepository.findAll()).thenReturn(List.of(first, second));
        when(templateControlRepository.countControlsByTemplateIds(List.of(1L, 2L)))
                .thenReturn(List.<Object[]>of(
                        new Object[]{1L, 4L},
                        new Object[]{2L, 2L}));

        List<com.nucleusteq.isms.dto.template.ProjectTemplateResponse> responses =
                templateService.listAll(null, false);

        assertEquals(List.of(4, 2), responses.stream()
                .map(response -> response.getControlCount())
                .toList());
        verify(templateControlRepository).countControlsByTemplateIds(List.of(1L, 2L));
    }

    private ControlsLibrary control(Long id) {
        return ControlsLibrary.builder()
                .id(id)
                .code("CONTROL-" + id)
                .name("Control " + id)
                .framework("SOC2")
                .build();
    }

    private TemplateControl link(ControlsLibrary control) {
        return TemplateControl.builder()
                .template(ProjectTemplate.builder().id(35L).build())
                .controlLibrary(control)
                .build();
    }
}
