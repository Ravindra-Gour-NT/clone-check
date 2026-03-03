package com.nucleusteq.isms.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nucleusteq.isms.dto.TrustServicesCriteriaRequest;
import com.nucleusteq.isms.dto.TrustServicesCriteriaResponse;
import com.nucleusteq.isms.service.TrustServicesCriteriaService;
import com.nucleusteq.isms.utils.JwtTokenProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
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
    @DisplayName("Should delete criteria successfully")
    void deleteCriteria() throws Exception {
        doNothing().when(service).delete(1L);

        mockMvc.perform(delete("/api/trust-services-criteria/1"))
                .andExpect(status().isOk());
    }
}