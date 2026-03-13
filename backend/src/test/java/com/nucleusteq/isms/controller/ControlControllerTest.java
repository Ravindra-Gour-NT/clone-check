package com.nucleusteq.isms.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nucleusteq.isms.dto.ControlDTO;
import com.nucleusteq.isms.service.ControlService;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import com.nucleusteq.isms.utils.JwtTokenProvider;

import com.nucleusteq.isms.model.Control.ControlStatus;
import org.springframework.core.io.ByteArrayResource;
import com.nucleusteq.isms.dto.ControlCreateRequest;
import com.nucleusteq.isms.dto.ControlUpdateRequest;
import com.nucleusteq.isms.dto.ControlStatusUpdateRequest;
import org.junit.jupiter.api.Test;
import java.util.List;
import com.nucleusteq.isms.model.EvidenceFile;
import org.springframework.http.MediaType;

import org.springframework.mock.web.MockMultipartFile;

import static org.mockito.Mockito.doNothing;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;

import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@WebMvcTest(controllers = ControlController.class)
@AutoConfigureMockMvc(addFilters = false)
class ControlControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ControlService service;

    @MockBean
    private JwtTokenProvider tokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    @DisplayName("Should return all controls")
    @Test
    void getAllControls() throws Exception {

        ControlDTO dto = new ControlDTO();
        dto.setId(1L);
        dto.setControlCode("AC-01");

        when(service.getControlsWithFilters(null,null,null,null,null))
                .thenReturn(List.of(dto));

        mockMvc.perform(get("/api/controls"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].controlCode").value("AC-01"));
    }

    @Test
    @DisplayName("Should return controls by ID")
    void getControlById() throws Exception {

        ControlDTO dto = new ControlDTO();
        dto.setId(1L);
        dto.setControlCode("AC-01");

        when(service.getControlById(1L)).thenReturn(dto);

        mockMvc.perform(get("/api/controls/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.controlCode").value("AC-01"));
    }

    @Test
    @DisplayName("Should update status")
    void updateStatus() throws Exception {
        ControlStatusUpdateRequest request = new ControlStatusUpdateRequest();
        request.setStatus(ControlStatus.IN_PROGRESS);

        ControlDTO dto = new ControlDTO();
        dto.setId(1L);
        dto.setControlCode("AC-01");

        when(service.updateStatus(eq(1L), any())).thenReturn(dto);
        mockMvc.perform(patch("/api/controls/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());
    }

    @Test
    void getEvidenceFile() throws Exception {
        when(service.getEvidenceAttachmentPath(1L,1L))
                .thenReturn(Optional.of("file.pdf"));

        when(service.getEvidenceFileResource(any()))
                .thenReturn(new ByteArrayResource("data".getBytes()));

        mockMvc.perform(get("/api/controls/1/evidence/1/file"))
                .andExpect(status().isOk());
    }


    @Test
    void getControlsByPolicy() throws Exception {
        ControlDTO dto = new ControlDTO();
        dto.setId(1L);
        dto.setControlCode("AC-01");

        when(service.getControlsByPolicy(1L))
                .thenReturn(List.of(dto));

        mockMvc.perform(get("/api/controls/policy/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].controlCode").value("AC-01"));
    }

    @Test
    void searchControls() throws Exception {
        ControlDTO dto = new ControlDTO();
        dto.setControlCode("AC-01");

        when(service.searchControls("AC"))
                .thenReturn(List.of(dto));

        mockMvc.perform(get("/api/controls/search")
                        .param("keyword","AC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].controlCode").value("AC-01"));
    }

    @Test
    void createControl() throws Exception {
        ControlCreateRequest req = new ControlCreateRequest();
        req.setControlCode("AC-02");

        ControlDTO dto = new ControlDTO();
        dto.setControlCode("AC-02");

        when(service.createControl(any())).thenReturn(dto);

        mockMvc.perform(post("/api/controls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.controlCode").value("AC-02"));
    }

    @Test
    void updateControl() throws Exception {
        ControlUpdateRequest req = new ControlUpdateRequest();
        req.setReasonForChange("Updating control");   // REQUIRED FIELD

        ControlDTO dto = new ControlDTO();
        dto.setControlCode("AC-01");

        when(service.updateControl(eq(1L), any())).thenReturn(dto);

        mockMvc.perform(put("/api/controls/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk());
    }

    @Test
    void deleteControl() throws Exception {
        doNothing().when(service).deleteControl(eq(1L),any());

        mockMvc.perform(delete("/api/controls/1")
                .param("reason","cleanup"))
                .andExpect(status().isNoContent());
    }

    @Test
    void getExternalAuditQueue() throws Exception {
        when(service.getExternalAuditQueue())
                .thenReturn(List.of());

        mockMvc.perform(get("/api/controls/external-audit-queue"))
                .andExpect(status().isOk());
    }

    @Test
    void uploadControlsFromCSV() throws Exception {
        MockMultipartFile file =
                new MockMultipartFile(
                        "file",
                        "controls.csv",
                        "text/csv",
                        "data".getBytes()
                );

        when(service.uploadControlsFromCSV(any(),eq(1L)))
                .thenReturn(List.of());

        mockMvc.perform(multipart("/api/controls/upload-csv")
                        .file(file)
                        .param("policyId","1"))
                .andExpect(status().isOk());
    }

    @Test
    void attachEvidenceFile() throws Exception {
        MockMultipartFile file =
                new MockMultipartFile(
                        "file",
                        "test.pdf",
                        "application/pdf",
                        "data".getBytes()
                );
        doNothing().when(service)
                .attachEvidenceFile(eq(1L),eq(1L),any(),eq("comment"));

        mockMvc.perform(multipart("/api/controls/1/evidence/1/attach")
                        .file(file)
                        .param("comment","comment"))
                .andExpect(status().isOk());
    }

    @Test
    void clearEvidenceAttachment() throws Exception {
        doNothing().when(service)
                .clearEvidenceAttachment(1L,1L);

        mockMvc.perform(delete("/api/controls/1/evidence/1/attachment"))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteEvidenceFile() throws Exception {
        doNothing().when(service)
                .deleteEvidenceFile(1L,1L,1L);

        mockMvc.perform(delete("/api/controls/1/evidence/1/files/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void getEvidenceFileById() throws Exception {
        EvidenceFile file = new EvidenceFile();
        file.setStorageKey("file.pdf");
        file.setFileName("file.pdf");
        file.setContentType("application/pdf");

        when(service.getEvidenceFileById(1L,1L,1L))
                .thenReturn(Optional.of(file));

        when(service.getEvidenceFileResource(any()))
                .thenReturn(new ByteArrayResource("data".getBytes()));

        mockMvc.perform(get("/api/controls/1/evidence/1/files/1"))
                .andExpect(status().isOk());
    }
}