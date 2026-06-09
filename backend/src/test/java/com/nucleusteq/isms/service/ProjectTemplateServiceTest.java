package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.ProjectTemplateRequest;
import com.nucleusteq.isms.dto.ProjectTemplateResponse;
import com.nucleusteq.isms.dto.ControlDTO;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Control;
import com.nucleusteq.isms.model.ProjectTemplate;
import com.nucleusteq.isms.repository.ControlRepository;
import com.nucleusteq.isms.repository.ProjectTemplateRepository;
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
    private ControlRepository controlRepository;

    @InjectMocks
    private ProjectTemplateService templateService;

    private ProjectTemplate template;
    private Control control;

    @BeforeEach
    void setUp() {
        template = ProjectTemplate.builder()
                .id(1L)
                .name("SOC2 Type II")
                .framework("SOC2")
                .version("2023")
                .isActive(true)
                .controls(new ArrayList<>())
                .build();

        control = Control.builder()
                .controlId(1L)
                .controlCode("CC1.1")
                .controlStatement("Statement")
                .isActive(true)
                .build();
    }

    @Test
    @DisplayName("Should create project template successfully")
    void testCreateTemplateSuccess() {
        ProjectTemplateRequest request = ProjectTemplateRequest.builder()
                .name("SOC2 Type II")
                .framework("SOC2")
                .version("2023")
                .controlIds(List.of(1L))
                .build();

        when(templateRepository.existsByName("SOC2 Type II")).thenReturn(false);
        when(controlRepository.findAllById(List.of(1L))).thenReturn(List.of(control));
        when(templateRepository.save(any(ProjectTemplate.class))).thenReturn(template);

        ProjectTemplateResponse response = templateService.create(request);

        assertNotNull(response);
        assertEquals("SOC2 Type II", response.getName());
        assertEquals("SOC2", response.getFramework());
        verify(templateRepository, times(1)).save(any(ProjectTemplate.class));
    }

    @Test
    @DisplayName("Should throw exception when template name already exists")
    void testCreateTemplateDuplicateName() {
        ProjectTemplateRequest request = ProjectTemplateRequest.builder()
                .name("SOC2 Type II")
                .framework("SOC2")
                .build();

        when(templateRepository.existsByName("SOC2 Type II")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> 
            templateService.create(request)
        );
        verify(templateRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should get template by ID successfully")
    void testGetTemplateByIdSuccess() {
        when(templateRepository.findByIdWithControls(1L)).thenReturn(Optional.of(template));

        ProjectTemplateResponse response = templateService.getById(1L);

        assertNotNull(response);
        assertEquals("SOC2 Type II", response.getName());
    }

    @Test
    @DisplayName("Should throw exception when template not found")
    void testGetTemplateByIdNotFound() {
        when(templateRepository.findByIdWithControls(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> 
            templateService.getById(999L)
        );
    }

    @Test
    @DisplayName("Should get all templates successfully")
    void testGetAllTemplatesSuccess() {
        when(templateRepository.findAllWithControls()).thenReturn(List.of(template));

        var response = templateService.listAll();

        assertNotNull(response);
        assertEquals(1, response.size());
        assertEquals("SOC2 Type II", response.get(0).getName());
    }

    @Test
    @DisplayName("Should update template successfully")
    void testUpdateTemplateSuccess() {
        ProjectTemplateRequest request = ProjectTemplateRequest.builder()
                .name("Updated SOC2")
                .framework("SOC2")
                .version("2024")
                .build();

        template.setName("Updated SOC2");
        template.setVersion("2024");

        when(templateRepository.findById(1L)).thenReturn(Optional.of(template));
        when(templateRepository.save(any(ProjectTemplate.class))).thenReturn(template);

        ProjectTemplateResponse response = templateService.update(1L, request);

        assertNotNull(response);
        assertEquals("Updated SOC2", response.getName());
        verify(templateRepository, times(1)).save(any(ProjectTemplate.class));
    }

    @Test
    @DisplayName("Should delete template successfully")
    void testDeleteTemplateSuccess() {
        when(templateRepository.findById(1L)).thenReturn(Optional.of(template));

        templateService.delete(1L, "");

        verify(templateRepository, times(1)).delete(template);
    }

    @Test
    @DisplayName("Should toggle template status successfully")
    void testToggleStatusSuccess() {
        when(templateRepository.findById(1L)).thenReturn(Optional.of(template));
        when(templateRepository.save(any(ProjectTemplate.class))).thenReturn(template);

        ProjectTemplateResponse response = templateService.toggleStatus(1L);

        assertNotNull(response);
        assertFalse(response.getIsActive());
        verify(templateRepository, times(1)).save(any(ProjectTemplate.class));
    }

    @Test
    @DisplayName("Should get all active templates successfully")
    void testGetAllActiveTemplatesSuccess() {
        when(templateRepository.findAllByIsActiveTrue()).thenReturn(List.of(template));

        var response = templateService.getAllActive();

        assertNotNull(response);
        assertEquals(1, response.size());
    }

    @Test
    @DisplayName("Should get templates by framework successfully")
    void testGetByFrameworkSuccess() {
        when(templateRepository.findByFramework("SOC2")).thenReturn(List.of(template));

        var response = templateService.getByFramework("SOC2");

        assertNotNull(response);
        assertEquals(1, response.size());
        assertEquals("SOC2", response.get(0).getFramework());
    }

    @Test
    @DisplayName("Should get controls by template ID successfully")
    void testGetControlsByTemplateIdSuccess() {
        template.setControls(List.of(control));

        when(templateRepository.findByIdWithControls(1L)).thenReturn(Optional.of(template));

        var response = templateService.getControlsByTemplateId(1L);

        assertNotNull(response);
        assertEquals(1, response.size());
    }

    @Test
    @DisplayName("Should throw exception when getting controls from non-existent template")
    void testGetControlsByTemplateIdNotFound() {
        when(templateRepository.findByIdWithControls(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> 
            templateService.getControlsByTemplateId(999L)
        );
    }

    @Test
    @DisplayName("Should handle empty controls list")
    void testGetControlsByTemplateIdEmpty() {
        template.setControls(new ArrayList<>());

        when(templateRepository.findByIdWithControls(1L)).thenReturn(Optional.of(template));

        var response = templateService.getControlsByTemplateId(1L);

        assertNotNull(response);
        assertEquals(0, response.size());
    }
}