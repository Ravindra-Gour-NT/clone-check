package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.project.CustomProjectCreateRequest;
import com.nucleusteq.isms.dto.project.ProjectAllotRequest;
import com.nucleusteq.isms.dto.project.ProjectSummaryResponse;
import com.nucleusteq.isms.service.ProjectAllocationService;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ProjectControllerTest {

    @Mock
    private ProjectAllocationService projectAllocationService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new ProjectController(projectAllocationService))
                .build();
    }

    @Test
    void allotProjectReturnsCreatedSummary() throws Exception {
        ProjectSummaryResponse response = ProjectSummaryResponse.builder()
                .id(10L)
                .name("Acme SOC2 2026 Audit")
                .organizationId(1L)
                .organizationName("Acme Corp")
                .templateId(2L)
                .templateName("SOC 2 Type II")
                .framework("SOC2")
                .status("ACTIVE")
                .totalControls(15)
                .activeControls(15)
                .disabledControls(0)
                .createdAt(OffsetDateTime.now())
                .build();

        when(projectAllocationService.allotProjectToOrganization(eq(1L), any(ProjectAllotRequest.class), any()))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/organizations/1/projects/allot")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "templateId": 2,
                                  "projectName": "Acme SOC2 2026 Audit",
                                  "description": "Annual audit cycle"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(10))
                .andExpect(jsonPath("$.data.totalControls").value(15))
                .andExpect(jsonPath("$.data.name").value("Acme SOC2 2026 Audit"));

        verify(projectAllocationService).allotProjectToOrganization(eq(1L), any(ProjectAllotRequest.class), any());
    }

    @Test
    void createCustomProjectReturnsCreatedSummary() throws Exception {
        ProjectSummaryResponse response = ProjectSummaryResponse.builder()
                .id(11L)
                .name("Acme Internal HIPAA")
                .organizationId(1L)
                .organizationName("Acme Corp")
                .templateId(null)
                .framework("HIPAA")
                .status("ACTIVE")
                .totalControls(0)
                .activeControls(0)
                .disabledControls(0)
                .build();

        when(projectAllocationService.createCustomProject(eq(1L), any(CustomProjectCreateRequest.class), any()))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/organizations/1/projects/custom")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Acme Internal HIPAA",
                                  "targetFramework": "HIPAA",
                                  "description": "Internal HIPAA self-assessment"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(11))
                .andExpect(jsonPath("$.data.name").value("Acme Internal HIPAA"));

        verify(projectAllocationService).createCustomProject(eq(1L), any(CustomProjectCreateRequest.class), any());
    }

    @Test
    void getOrganizationProjectsReturnsList() throws Exception {
        ProjectSummaryResponse p1 = ProjectSummaryResponse.builder()
                .id(10L)
                .name("Acme SOC2")
                .organizationId(1L)
                .build();

        when(projectAllocationService.getOrganizationProjects(1L)).thenReturn(List.of(p1));

        mockMvc.perform(get("/api/v1/organizations/1/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(10));

        verify(projectAllocationService).getOrganizationProjects(1L);
    }

    @Test
    void getProjectByIdReturnsProject() throws Exception {
        ProjectSummaryResponse p1 = ProjectSummaryResponse.builder()
                .id(10L)
                .name("Acme SOC2")
                .organizationId(1L)
                .build();

        when(projectAllocationService.getProjectById(1L, 10L)).thenReturn(p1);

        mockMvc.perform(get("/api/v1/organizations/1/projects/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(10));

        verify(projectAllocationService).getProjectById(1L, 10L);
    }
}
