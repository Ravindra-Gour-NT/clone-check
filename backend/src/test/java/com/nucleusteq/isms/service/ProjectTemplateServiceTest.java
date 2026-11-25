package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.template.ProjectTemplateRequest;
import com.nucleusteq.isms.model.ControlsLibrary;
import com.nucleusteq.isms.model.ProjectTemplate;
import com.nucleusteq.isms.model.TemplateControl;
import com.nucleusteq.isms.repository.ControlsLibraryRepository;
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
    private ControlsLibraryRepository controlsLibraryRepository;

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
                .templateControls(new ArrayList<>(List.of(retainedLink, removedLink)))
                .build();
        ProjectTemplateRequest request = ProjectTemplateRequest.builder()
                .name("Template")
                .framework("SOC2")
                .controlLibraryIds(List.of(1L, 3L, 3L))
                .build();

        when(templateRepository.findById(35L)).thenReturn(Optional.of(template));
        when(controlsLibraryRepository.findAllById(List.of(3L)))
                .thenReturn(List.of(addedControl));
        when(templateRepository.save(template)).thenReturn(template);

        templateService.update(35L, request);

        assertEquals(2, template.getTemplateControls().size());
        assertSame(retainedLink, template.getTemplateControls().get(0));
        assertEquals(3L, template.getTemplateControls().get(1).getControlLibrary().getId());
        verify(templateControlRepository, never()).deleteByTemplateId(35L);
        verify(templateControlRepository, never()).save(org.mockito.ArgumentMatchers.any());
        verify(controlsLibraryRepository).findAllById(List.of(3L));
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
