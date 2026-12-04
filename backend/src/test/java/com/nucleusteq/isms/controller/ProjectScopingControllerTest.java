package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.scoping.BulkDepartmentAssignRequest;
import com.nucleusteq.isms.dto.scoping.ControlScopingRequest;
import com.nucleusteq.isms.dto.scoping.ProjectControlDto;
import com.nucleusteq.isms.dto.scoping.SupplementalControlRequest;
import com.nucleusteq.isms.exceptionhandler.GlobalExceptionHandler;
import com.nucleusteq.isms.service.ProjectScopingService;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ProjectScopingControllerTest {

    @Mock
    private ProjectScopingService scopingService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new ProjectScopingController(scopingService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getProjectControls_returns200() throws Exception {
        ProjectControlDto dto = ProjectControlDto.builder().id(1L).controlCode("CC1.1").build();
        when(scopingService.getProjectControls(10L, true, null, null, 0, 50))
                .thenReturn(new PageImpl<>(List.of(dto), PageRequest.of(0, 50), 1));

        mockMvc.perform(get("/api/v1/projects/10/controls"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].controlCode").value("CC1.1"));
    }

    @Test
    void disableControl_shortReason_returns400() throws Exception {
        mockMvc.perform(patch("/api/v1/projects/10/controls/50/disable")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "reason": "short" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void disableControl_validReason_returns200() throws Exception {
        ProjectControlDto dto = ProjectControlDto.builder().id(50L).isDisabled(true).currentStatus("DISABLED").build();
        when(scopingService.disableControl(eq(10L), eq(50L), any(ControlScopingRequest.class))).thenReturn(dto);

        mockMvc.perform(patch("/api/v1/projects/10/controls/50/disable")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "reason": "Not applicable to cloud-only infrastructure" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.isDisabled").value(true));
    }

    @Test
    void addSupplementalControl_returns201() throws Exception {
        ProjectControlDto dto = ProjectControlDto.builder().id(51L).controlCode("A.8.1").build();
        when(scopingService.addSupplementalControl(eq(10L), any(SupplementalControlRequest.class))).thenReturn(dto);

        mockMvc.perform(post("/api/v1/projects/10/controls/supplemental")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "controlLibraryId": 200, "priority": "HIGH" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.controlCode").value("A.8.1"));
    }

    @Test
    void bulkAssignDepartment_returns200() throws Exception {
        ProjectControlDto dto = ProjectControlDto.builder().id(50L).assignedDeptId(5L).build();
        when(scopingService.bulkAssignDepartment(eq(10L), any(BulkDepartmentAssignRequest.class)))
                .thenReturn(List.of(dto));

        mockMvc.perform(post("/api/v1/projects/10/controls/assign-departments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "projectControlIds": [50], "departmentId": 5 }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].assignedDeptId").value(5));
    }
}
