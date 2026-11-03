package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.DepartmentRenameRequestDto;
import com.nucleusteq.isms.dto.DepartmentRequestDto;
import com.nucleusteq.isms.dto.DepartmentResponseDto;
import com.nucleusteq.isms.dto.DepartmentStatusRequestDto;
import com.nucleusteq.isms.service.DepartmentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class DepartmentControllerTest {

    @Mock
    private DepartmentService departmentService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new DepartmentController(departmentService))
                .build();
    }

    @Test
    void createDepartmentReturnsCreatedDepartment() throws Exception {
        DepartmentResponseDto response = DepartmentResponseDto.builder()
                .id(12L)
                .name("IT")
                .global(true)
                .build();
        when(departmentService.createDepartment(any(DepartmentRequestDto.class)))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/departments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"IT"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(12))
                .andExpect(jsonPath("$.name").value("IT"))
                .andExpect(jsonPath("$.global").value(true));

        verify(departmentService).createDepartment(any(DepartmentRequestDto.class));
    }

    @Test
    void getAllDepartmentsReturnsDepartments() throws Exception {
        when(departmentService.getAllDepartments()).thenReturn(List.of(
                DepartmentResponseDto.builder()
                        .id(12L)
                        .name("IT")
                        .global(true)
                        .build()
        ));

        mockMvc.perform(get("/api/v1/departments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(12))
                .andExpect(jsonPath("$[0].name").value("IT"));

        verify(departmentService).getAllDepartments();
    }

    @Test
    void getDepartmentByIdReturnsDepartment() throws Exception {
        when(departmentService.getDepartmentById(12L)).thenReturn(
                DepartmentResponseDto.builder()
                        .id(12L)
                        .name("IT")
                        .global(true)
                        .build()
        );

        mockMvc.perform(get("/api/v1/departments/12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(12))
                .andExpect(jsonPath("$.name").value("IT"));

        verify(departmentService).getDepartmentById(12L);
    }

    @Test
    void renameDepartmentPassesNameRequestToService() throws Exception {
        when(departmentService.renameDepartment(
                eq(12L),
                any(DepartmentRenameRequestDto.class)
        )).thenReturn(
                DepartmentResponseDto.builder()
                        .id(12L)
                        .name("Technology")
                        .global(true)
                        .build()
        );

        mockMvc.perform(patch("/api/v1/departments/12")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Technology"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Technology"));

        verify(departmentService).renameDepartment(
                eq(12L),
                any(DepartmentRenameRequestDto.class)
        );
    }

    @Test
    void updateDepartmentStatusPassesStatusRequestToService() throws Exception {
        when(departmentService.updateDepartmentStatus(
                eq(12L),
                any(DepartmentStatusRequestDto.class)
        )).thenReturn(
                DepartmentResponseDto.builder()
                        .id(12L)
                        .name("IT")
                        .global(true)
                        .active(false)
                        .build()
        );

        mockMvc.perform(patch("/api/v1/departments/12/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"isActive":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        verify(departmentService).updateDepartmentStatus(
                eq(12L),
                any(DepartmentStatusRequestDto.class)
        );
    }

    @Test
    void updateDepartmentStatusRejectsMissingActiveValue() throws Exception {
        mockMvc.perform(patch("/api/v1/departments/12/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
