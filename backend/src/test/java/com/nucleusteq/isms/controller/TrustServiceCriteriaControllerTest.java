package com.nucleusteq.isms.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nucleusteq.isms.dto.TrustServicesCriteriaRequest;
import com.nucleusteq.isms.dto.TrustServicesCriteriaResponse;
import com.nucleusteq.isms.service.TrustServicesCriteriaService;
import com.nucleusteq.isms.utils.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.List;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doNothing;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TrustServicesCriteriaControllerTest {

    private MockMvc mockMvc;
    private TrustServicesCriteriaService service;
    private JwtTokenProvider tokenProvider;
    private ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setup() {
        service = Mockito.mock(TrustServicesCriteriaService.class);
        tokenProvider = Mockito.mock(JwtTokenProvider.class);

        TrustServicesCriteriaController controller =
                new TrustServicesCriteriaController(service, tokenProvider);

        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void getAllCriteria() throws Exception {
        TrustServicesCriteriaResponse res =
                new TrustServicesCriteriaResponse(
                        1L,
                        1L,
                        "Security",
                        "Description",
                        null,
                        1L,
                        null,
                        1L,
                        null
                );

        when(service.getAll(null)).thenReturn(List.of(res));
        mockMvc.perform(get("/api/trust-services-criteria"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].name").value("Security"));
    }

    @Test
    void deleteCriteria() throws Exception {
        doNothing().when(service).delete(1L);
        mockMvc.perform(delete("/api/trust-services-criteria/1"))
                .andExpect(status().isOk());
    }
}