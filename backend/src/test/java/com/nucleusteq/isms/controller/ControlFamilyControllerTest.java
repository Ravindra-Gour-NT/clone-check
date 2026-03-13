package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.utils.JwtTokenProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nucleusteq.isms.dto.ControlFamilyRequest;
import com.nucleusteq.isms.dto.ControlFamilyResponse;
import com.nucleusteq.isms.service.ControlFamilyService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import org.springframework.test.web.servlet.MockMvc;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doNothing;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;

@WebMvcTest(controllers = ControlFamilyController.class)
@AutoConfigureMockMvc(addFilters = false)
class ControlFamilyControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ControlFamilyService service;
    @MockBean
    private JwtTokenProvider tokenProvider;
    @Autowired
    private ObjectMapper objectMapper;

    @DisplayName("Should return all control families")
    @Test
    void getAllControlFamilies() throws Exception {
        ControlFamilyResponse res = ControlFamilyResponse.builder()
                .controlFamilyId(1L)
                .policyId(1L)
                .name("Access Control")
                .description("Access related controls")
                .status("ACTIVE")
                .createdBy(1L)
                .createdAt(LocalDateTime.now())
                .updatedBy(1L)
                .updatedAt(LocalDateTime.now())
                .build();

        when(service.listAll()).thenReturn(List.of(res));

        mockMvc.perform(get("/api/control-families"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Access Control"));
    }

    @Test
    void getControlFamilyById() throws Exception {
        ControlFamilyResponse res = ControlFamilyResponse.builder()
                .controlFamilyId(1L)
                .policyId(1L)
                .name("Access Control")
                .description("Access related controls")
                .status("ACTIVE")
                .createdBy(1L)
                .createdAt(LocalDateTime.now())
                .updatedBy(1L)
                .updatedAt(LocalDateTime.now())
                .build();

        when(service.getById(1L)).thenReturn(res);

        mockMvc.perform(get("/api/control-families/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Access Control"));
    }

    @Test
    void createControlFamily() throws Exception {
        ControlFamilyRequest req = new ControlFamilyRequest();
        req.setPolicyId(1L);
        req.setName("Network Security");
        req.setDescription("Network related controls");

        ControlFamilyResponse res = ControlFamilyResponse.builder()
                .controlFamilyId(1L)
                .policyId(1L)
                .name("Network Security")
                .description("Network related controls")
                .status("ACTIVE")
                .createdBy(1L)
                .createdAt(LocalDateTime.now())
                .updatedBy(1L)
                .updatedAt(LocalDateTime.now())
                .build();

        when(service.create(any())).thenReturn(res);

        mockMvc.perform(post("/api/control-families")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Network Security"));
    }

    @Test
    void updateControlFamily() throws Exception {
        ControlFamilyRequest req = new ControlFamilyRequest();
        req.setPolicyId(1L);
        req.setName("Updated Family");
        req.setDescription("Updated description");

        ControlFamilyResponse res = ControlFamilyResponse.builder()
                .controlFamilyId(1L)
                .policyId(1L)
                .name("Updated Family")
                .description("Updated description")
                .status("ACTIVE")
                .createdBy(1L)
                .createdAt(LocalDateTime.now())
                .updatedBy(1L)
                .updatedAt(LocalDateTime.now())
                .build();

        when(service.update(eq(1L),any())).thenReturn(res);

        mockMvc.perform(put("/api/control-families/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Family"));
    }

    @Test
    void deleteControlFamily() throws Exception {
        doNothing().when(service).delete(1L,"cleanup");

        mockMvc.perform(delete("/api/control-families/1")
                .param("reason","cleanup"))
                .andExpect(status().isNoContent());
    }

    @Test
    void toggleStatus() throws Exception {
        ControlFamilyResponse res = ControlFamilyResponse.builder()
                .controlFamilyId(1L)
                .policyId(1L)
                .name("Access Control")
                .description("Access related controls")
                .status("INACTIVE")
                .createdBy(1L)
                .createdAt(LocalDateTime.now())
                .updatedBy(1L)
                .updatedAt(LocalDateTime.now())
                .build();

        when(service.toggleStatus(1L)).thenReturn(res);
        mockMvc.perform(patch("/api/control-families/1/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"));
    }
}