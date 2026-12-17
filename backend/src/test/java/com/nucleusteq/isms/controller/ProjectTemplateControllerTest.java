package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.template.ControlSummaryDto;
import com.nucleusteq.isms.dto.template.ProjectTemplateDetailResponse;
import com.nucleusteq.isms.dto.template.ProjectTemplateRequest;
import com.nucleusteq.isms.dto.template.ProjectTemplateResponse;
import com.nucleusteq.isms.service.ProjectTemplateService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.OffsetDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ProjectTemplateControllerTest {

    @Mock
    private ProjectTemplateService templateService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new ProjectTemplateController(templateService))
                .build();
    }

    @Test
    void listAllTemplatesReturnsList() throws Exception {
        ProjectTemplateResponse t1 = ProjectTemplateResponse.builder()
                .id(1L)
                .name("SOC 2 Type II")
                .framework("SOC2")
                .version("2026.1")
                .isActive(true)
                .controlCount(15)
                .createdAt(OffsetDateTime.now())
                .build();

        when(templateService.listAll(null, null)).thenReturn(List.of(t1));

        mockMvc.perform(get("/api/v1/templates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].name").value("SOC 2 Type II"))
                .andExpect(jsonPath("$.data[0].controlCount").value(15));

        verify(templateService).listAll(null, null);
    }

    @Test
    void getByIdReturnsDetailResponse() throws Exception {
        ControlSummaryDto c1 = ControlSummaryDto.builder()
                .id(101L)
                .code("CC1.1")
                .name("Tone at the Top")
                .framework("SOC2")
                .build();

        ProjectTemplateDetailResponse detail = ProjectTemplateDetailResponse.builder()
                .id(1L)
                .name("SOC 2 Type II")
                .framework("SOC2")
                .isActive(true)
                .controlCount(1)
                .controls(List.of(c1))
                .build();

        when(templateService.getById(1L)).thenReturn(detail);

        mockMvc.perform(get("/api/v1/templates/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.controls[0].code").value("CC1.1"));

        verify(templateService).getById(1L);
    }

    @Test
    void createTemplateReturnsCreated() throws Exception {
        ProjectTemplateDetailResponse created = ProjectTemplateDetailResponse.builder()
                .id(5L)
                .name("ISO 27001 Standard")
                .framework("ISO27001")
                .version("2022")
                .isActive(true)
                .controlCount(0)
                .build();

        when(templateService.create(any(ProjectTemplateRequest.class))).thenReturn(created);

        mockMvc.perform(post("/api/v1/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "ISO 27001 Standard",
                                  "framework": "ISO27001",
                                  "version": "2022",
                                  "description": "ISO 27001 template",
                                  "controlLibraryIds": []
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(5))
                .andExpect(jsonPath("$.data.name").value("ISO 27001 Standard"));

        verify(templateService).create(any(ProjectTemplateRequest.class));
    }

    @Test
    void createTemplateRequiresVersionAndDescription() throws Exception {
        mockMvc.perform(post("/api/v1/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Incomplete Template",
                                  "framework": "SOC2",
                                  "controlLibraryIds": []
                                }
                                """))
                .andExpect(status().isBadRequest());

        verify(templateService, never()).create(any(ProjectTemplateRequest.class));
    }

    @Test
    void toggleStatusReturnsUpdatedStatus() throws Exception {
        ProjectTemplateResponse updated = ProjectTemplateResponse.builder()
                .id(1L)
                .name("SOC 2 Type II")
                .isActive(false)
                .build();

        when(templateService.toggleStatus(1L)).thenReturn(updated);

        mockMvc.perform(patch("/api/v1/templates/1/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.isActive").value(false));

        verify(templateService).toggleStatus(1L);
    }
}
