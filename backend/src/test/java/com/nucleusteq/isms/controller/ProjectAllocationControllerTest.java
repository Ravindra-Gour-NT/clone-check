package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.project.CustomProjectCreateRequest;
import com.nucleusteq.isms.dto.project.ProjectAllotRequest;
import com.nucleusteq.isms.dto.project.ProjectResponse;
import com.nucleusteq.isms.dto.project.ProjectUpdateRequest;
import com.nucleusteq.isms.exceptionhandler.GlobalExceptionHandler;
import com.nucleusteq.isms.service.ProjectAllocationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ProjectAllocationControllerTest {

    @Mock
    private ProjectAllocationService allocationService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new ProjectAllocationController(allocationService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void allotProject_returns201Created() throws Exception {
        ProjectResponse resp = ProjectResponse.builder()
                .id(1L)
                .organizationId(1L)
                .templateId(10L)
                .templateName("ISO 27001")
                .name("ISO Audit 2026")
                .totalControls(93)
                .activeControls(93)
                .disabledControls(0)
                .status("ACTIVE")
                .build();

        when(allocationService.allotProject(eq(1L), any(ProjectAllotRequest.class))).thenReturn(resp);

        mockMvc.perform(post("/api/v1/organizations/1/projects/allot")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "templateId": 10,
                                  "name": "ISO Audit 2026",
                                  "description": "Annual audit"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalControls").value(93))
                .andExpect(jsonPath("$.data.name").value("ISO Audit 2026"));

        verify(allocationService).allotProject(eq(1L), any(ProjectAllotRequest.class));
    }

    @Test
    void allotProject_missingTemplateId_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/organizations/1/projects/allot")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "ISO Audit 2026"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void createCustomProject_returns201Created() throws Exception {
        ProjectResponse resp = ProjectResponse.builder()
                .id(2L)
                .organizationId(1L)
                .templateId(null)
                .name("GDPR Custom")
                .targetFramework("GDPR")
                .totalControls(0)
                .status("ACTIVE")
                .build();

        when(allocationService.createCustomProject(eq(1L), any(CustomProjectCreateRequest.class))).thenReturn(resp);

        mockMvc.perform(post("/api/v1/organizations/1/projects/custom")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "GDPR Custom",
                                  "targetFramework": "GDPR"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.targetFramework").value("GDPR"))
                .andExpect(jsonPath("$.data.totalControls").value(0));
    }

    @Test
    void getOrgProjects_returns200Page() throws Exception {
        ProjectResponse resp = ProjectResponse.builder().id(1L).name("Audit").build();
        when(allocationService.getOrgProjects(1L, 0, 20))
                .thenReturn(new PageImpl<>(List.of(resp), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/organizations/1/projects?page=0&size=20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].name").value("Audit"));
    }

    @Test
    void getOrgProjects_invalidPagination_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/organizations/1/projects?page=-1&size=0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void updateProject_returns200() throws Exception {
        ProjectResponse resp = ProjectResponse.builder().id(1L).name("Updated").status("ACTIVE").build();
        when(allocationService.updateProject(eq(1L), eq(1L), any(ProjectUpdateRequest.class))).thenReturn(resp);

        mockMvc.perform(put("/api/v1/organizations/1/projects/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Updated",
                                  "status": "ACTIVE"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Updated"));
    }

    @Test
    void updateProject_rejectsDeprecatedStatus() throws Exception {
        mockMvc.perform(put("/api/v1/organizations/1/projects/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Updated",
                                  "status": "ARCHIVED"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void archiveProject_returns200() throws Exception {
        mockMvc.perform(delete("/api/v1/organizations/1/projects/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(allocationService).archiveProject(1L, 1L);
    }
}
