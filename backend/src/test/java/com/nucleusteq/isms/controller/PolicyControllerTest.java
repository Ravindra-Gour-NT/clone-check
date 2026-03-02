package com.nucleusteq.isms.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nucleusteq.isms.model.Policy;
import com.nucleusteq.isms.service.FileStorageService;
import com.nucleusteq.isms.service.PolicyService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doNothing;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PolicyControllerTest {

    private MockMvc mockMvc;

    @Mock
    private PolicyService service;

    @Mock
    private FileStorageService fileStorageService;

    @InjectMocks
    private PolicyController controller;

    private ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setup() {

        MockitoAnnotations.openMocks(this);

        mockMvc = MockMvcBuilders
                .standaloneSetup(controller)
                .build();
    }

    @Test
    void getAllPolicies() throws Exception {

        Policy policy = new Policy();
        policy.setPolicyId(1L);
        policy.setName("Security Policy");

        when(service.getAll()).thenReturn(List.of(policy));

        mockMvc.perform(get("/api/policies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Security Policy"));
    }

    @Test
    void getPolicyById() throws Exception {

        Policy policy = new Policy();
        policy.setPolicyId(1L);
        policy.setName("Security Policy");

        when(service.getById(1L)).thenReturn(policy);

        mockMvc.perform(get("/api/policies/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Security Policy"));
    }

    @Test
    void createPolicy() throws Exception {

        Policy policy = new Policy();
        policy.setName("New Policy");

        when(service.create(Mockito.any())).thenReturn(policy);

        mockMvc.perform(post("/api/policies")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(policy)))
                .andExpect(status().isCreated());
    }

    @Test
    void deletePolicy() throws Exception {

        doNothing().when(service).delete(1L);

        mockMvc.perform(delete("/api/policies/1"))
                .andExpect(status().isNoContent());
    }
}