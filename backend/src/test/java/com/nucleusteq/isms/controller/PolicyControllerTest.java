package com.nucleusteq.isms.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nucleusteq.isms.model.Policy;
import com.nucleusteq.isms.service.FileStorageService;
import com.nucleusteq.isms.service.PolicyService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.core.io.Resource;
import org.springframework.test.web.servlet.MockMvc;
import java.util.List;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import org.springframework.mock.web.MockMultipartFile;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = PolicyController.class)
@AutoConfigureMockMvc(addFilters = false)
class PolicyControllerTest extends WebMvcSecurityMocks {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PolicyService service;

    @MockBean
    private FileStorageService fileStorageService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Should return all policies")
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
    void getPolicyFile() throws Exception {
        Policy policy = new Policy();
        policy.setPolicyId(1L);
        policy.setFilePath("uploads/policies/policy.pdf");
        Resource resource = mock(Resource.class);
        when(resource.getFilename()).thenReturn("policy.pdf");

        when(service.getById(1L)).thenReturn(policy);
        when(fileStorageService.getPolicyFileResource(policy.getFilePath()))
                .thenReturn(resource);

        mockMvc.perform(get("/api/policies/1/file"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should return policy by id")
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
    @DisplayName("Should create policy successfully")
    void createPolicy() throws Exception {
        Policy policy = new Policy();
        policy.setName("New Policy");

        when(service.create(any())).thenReturn(policy);

        mockMvc.perform(post("/api/policies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(policy)))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("Should delete policy successfully")
    void deletePolicy() throws Exception {
        doNothing().when(service).delete(1L, "test");

        mockMvc.perform(delete("/api/policies/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void updatePolicy() throws Exception {
        Policy policy = new Policy();
        policy.setPolicyId(1L);
        policy.setName("Updated");

        when(service.update(eq(1L), any())).thenReturn(policy);

        mockMvc.perform(put("/api/policies/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(policy)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated"));
    }

    @Test
    void updatePolicyStatus() throws Exception {
        Policy policy = new Policy();
        policy.setPolicyId(1L);
        policy.setStatus(Policy.Status.ACTIVE);

        when(service.getById(1L)).thenReturn(policy);
        when(service.update(eq(1L),any())).thenReturn(policy);

        mockMvc.perform(patch("/api/policies/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("\"ACTIVE\""))
                .andExpect(status().isOk());
    }

    @Test
    void uploadPolicyFile() throws Exception {
        MockMultipartFile file =
                new MockMultipartFile(
                        "file",
                        "policy.pdf",
                        "application/pdf",
                        "data".getBytes()
                );

        Policy policy = new Policy();
        policy.setPolicyId(1L);

        when(fileStorageService.savePolicyFile(any()))
                .thenReturn("uploads/policies/policy.pdf");

        when(service.getById(1L)).thenReturn(policy);
        when(service.updateFilePath(eq(1L), any())).thenReturn(policy);

        mockMvc.perform(multipart("/api/policies/1/upload")
                        .file(file))
                .andExpect(status().isOk());
    }
}