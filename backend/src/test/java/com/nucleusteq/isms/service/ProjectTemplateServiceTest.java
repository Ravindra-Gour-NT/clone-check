package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.template.ProjectTemplateDetailResponse;
import com.nucleusteq.isms.dto.template.ProjectTemplateRequest;
import com.nucleusteq.isms.dto.template.ProjectTemplateResponse;
import com.nucleusteq.isms.exceptionhandler.DuplicateResourceException;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.ControlsLibrary;
import com.nucleusteq.isms.model.ProjectTemplate;
import com.nucleusteq.isms.model.TemplateControl;
import com.nucleusteq.isms.repository.ControlsLibraryRepository;
import com.nucleusteq.isms.repository.ProjectTemplateRepository;
import com.nucleusteq.isms.repository.TemplateControlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectTemplateServiceTest {

    @Mock
    private ProjectTemplateRepository templateRepository;

    @Mock
    private TemplateControlRepository templateControlRepository;

    @Mock
    private ControlsLibraryRepository controlsLibraryRepository;

    @InjectMocks
    private ProjectTemplateService templateService;

    private ProjectTemplate sampleTemplate;
    private ControlsLibrary control1;

    @BeforeEach
    void setUp() {
        control1 = ControlsLibrary.builder()
                .id(1L)
                .code("AC-1")
                .name("Access Control Policy")
                .framework("SOC2")
                .build();

        sampleTemplate = ProjectTemplate.builder()
                .id(10L)
                .name("SOC 2 Type II Baseline")
                .framework("SOC2")
                .version("1.0")
                .isActive(true)
                .templateControls(new ArrayList<>())
                .build();
    }

    @Test
    @DisplayName("create - Success: Saves template and links controls")
    void createTemplate_Success_WithControls() {
        ProjectTemplateRequest request = ProjectTemplateRequest.builder()
                .name("SOC 2 Type II Baseline")
                .framework("SOC2")
                .version("1.0")
                .controlLibraryIds(List.of(1L))
                .build();

        when(templateRepository.existsByName("SOC 2 Type II Baseline")).thenReturn(false);
        when(templateRepository.save(any(ProjectTemplate.class))).thenReturn(sampleTemplate);
        when(controlsLibraryRepository.findAllById(List.of(1L))).thenReturn(List.of(control1));

        ProjectTemplateDetailResponse response = templateService.create(request);

        assertNotNull(response);
        assertEquals("SOC 2 Type II Baseline", response.getName());
        assertEquals("SOC2", response.getFramework());
        assertTrue(response.getIsActive());

        verify(templateControlRepository).save(any(TemplateControl.class));
    }

    @Test
    @DisplayName("create - Fails when template name already exists")
    void createTemplate_ThrowsDuplicate_WhenNameExists() {
        ProjectTemplateRequest request = ProjectTemplateRequest.builder()
                .name("Duplicate Template")
                .framework("SOC2")
                .build();

        when(templateRepository.existsByName("Duplicate Template")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () ->
                templateService.create(request));

        verify(templateRepository, never()).save(any());
    }

    @Test
    @DisplayName("getById - Fails when template ID does not exist")
    void getById_ThrowsNotFound_WhenMissing() {
        when(templateRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                templateService.getById(999L));
    }

    @Test
    @DisplayName("listAll - Filters templates by framework")
    void listAll_FilterByFramework() {
        when(templateRepository.findByFrameworkIgnoreCase("SOC2")).thenReturn(List.of(sampleTemplate));

        List<ProjectTemplateResponse> list = templateService.listAll("SOC2", null);

        assertEquals(1, list.size());
        assertEquals("SOC2", list.get(0).getFramework());
        verify(templateRepository).findByFrameworkIgnoreCase("SOC2");
    }

    @Test
    @DisplayName("toggleStatus - Toggles boolean isActive")
    void toggleStatus_Success() {
        when(templateRepository.findById(10L)).thenReturn(Optional.of(sampleTemplate));
        when(templateRepository.save(sampleTemplate)).thenReturn(sampleTemplate);

        ProjectTemplateResponse res = templateService.toggleStatus(10L);

        assertFalse(res.getIsActive()); // was true, toggled to false
        verify(templateRepository).save(sampleTemplate);
    }
}
