package com.nucleusteq.isms.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nucleusteq.isms.dto.TrustServicesCriteriaRequest;
import com.nucleusteq.isms.dto.TrustServicesCriteriaResponse;
import com.nucleusteq.isms.service.TrustServicesCriteriaService;
import com.nucleusteq.isms.utils.JwtTokenProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doNothing;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = TrustServicesCriteriaController.class)
@AutoConfigureMockMvc(addFilters = false)
class TrustServicesCriteriaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TrustServicesCriteriaService service;

    @MockBean
    private JwtTokenProvider tokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void createCriteria() throws Exception {
        TrustServicesCriteriaRequest req = new TrustServicesCriteriaRequest();
        req.setPolicyId(1L);
        req.setName("Security");
        req.setDescription("Description");

        when(tokenProvider.getTokenFromRequest(any())).thenReturn("token");
        when(tokenProvider.getUserIdFromToken("token")).thenReturn(1L);

        TrustServicesCriteriaResponse res = new TrustServicesCriteriaResponse();

        when(service.create(any(), eq(1L))).thenReturn(res);

        mockMvc.perform(post("/api/trust-services-criteria")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should return all trust service criteria")
    void getAllCriteria() throws Exception {
        TrustServicesCriteriaResponse res =
                new TrustServicesCriteriaResponse(
                        1L,
                        1L,
                        "Security",
                        "Description",
                        null,
                        1L,
                        1L,
                        LocalDateTime.of(2024,1,1,0,0),
                        1L,
                        LocalDateTime.of(2024,1,1,0,0)
                );

        when(service.getAll(null)).thenReturn(List.of(res));
        mockMvc.perform(get("/api/trust-services-criteria"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].name").value("Security"));
    }

    @Test
    void getCriteriaById() throws Exception {
        TrustServicesCriteriaResponse res =
                new TrustServicesCriteriaResponse();

        when(service.getById(1L)).thenReturn(res);
        mockMvc.perform(get("/api/trust-services-criteria/1"))
                .andExpect(status().isOk());
    }

    @Test
    void updateCriteria() throws Exception {
        TrustServicesCriteriaRequest req = new TrustServicesCriteriaRequest();
        req.setPolicyId(1L);
        req.setName("Security");
        req.setDescription("Updated description");

        when(tokenProvider.getTokenFromRequest(any())).thenReturn("token");
        when(tokenProvider.getUserIdFromToken("token")).thenReturn(1L);

        when(service.update(eq(1L), any(), eq(1L)))
                .thenReturn(new TrustServicesCriteriaResponse());

        mockMvc.perform(put("/api/trust-services-criteria/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should delete criteria successfully")
    void deleteCriteria() throws Exception {
        when(tokenProvider.getTokenFromRequest(any())).thenReturn("token");
        when(tokenProvider.getUserIdFromToken("token")).thenReturn(1L);

        doNothing().when(service).delete(1L,"cleanup",1L);

        mockMvc.perform(delete("/api/trust-services-criteria/1")
                .param("reason","cleanup"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Deleted successfully"));
    }

    @Test
    void toggleStatus() throws Exception {
        when(tokenProvider.getTokenFromRequest(any()))
                .thenReturn("token");

        when(tokenProvider.getUserIdFromToken("token"))
                .thenReturn(1L);

        when(service.toggleStatus(1L,1L))
                .thenReturn(new TrustServicesCriteriaResponse());

        mockMvc.perform(patch("/api/trust-services-criteria/1/status"))
                .andExpect(status().isOk());
    }
}