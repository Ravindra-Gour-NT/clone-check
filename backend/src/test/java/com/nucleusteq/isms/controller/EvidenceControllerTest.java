package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.EvidenceResponseDTO;
import com.nucleusteq.isms.model.Evidence;
import com.nucleusteq.isms.service.EvidenceService;
import com.nucleusteq.isms.utils.JwtTokenProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = EvidenceController.class)
@AutoConfigureMockMvc(addFilters = false)
class EvidenceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private EvidenceService evidenceService;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private JwtTokenProvider tokenProvider;

    @Test
    @DisplayName("Should create evidence successfully with file upload")
    void testCreateEvidence() throws Exception {
        // Arrange
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test-evidence.pdf",
                "application/pdf",
                "test content".getBytes()
        );

        Long projectControlId = 1L;
        Long organizationId = 1L;

        EvidenceResponseDTO expectedResponse = EvidenceResponseDTO.builder()
                .id(1L)
                .fileName("test-evidence.pdf")
                .fileUrl("/storage/evidence/test-evidence.pdf")
                .description("Test evidence file")
                .uploadedAt(OffsetDateTime.now())
                .build();

        when(evidenceService.createEvidence(any(), eq(projectControlId), eq(organizationId)))
                .thenReturn(expectedResponse);

        // Act & Assert
        mockMvc.perform(multipart("/api/evidence")
                .file(file)
                .param("projectControlId", projectControlId.toString())
                .param("organizationId", organizationId.toString()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.fileName").value("test-evidence.pdf"))
                .andExpect(jsonPath("$.fileUrl").value("/storage/evidence/test-evidence.pdf"));
    }

    @Test
    @DisplayName("Should retrieve all evidence successfully")
    void testGetAllEvidence() throws Exception {
        // Arrange - create entity instances
        Evidence evidence1 = Evidence.builder()
                .id(1L)
                .fileName("evidence1.pdf")
                .fileUrl("/storage/evidence/evidence1.pdf")
                .description("First evidence")
                .uploadedAt(OffsetDateTime.now())
                .build();

        Evidence evidence2 = Evidence.builder()
                .id(2L)
                .fileName("evidence2.pdf")
                .fileUrl("/storage/evidence/evidence2.pdf")
                .description("Second evidence")
                .uploadedAt(OffsetDateTime.now())
                .build();

        when(evidenceService.getAllEvidence())
                .thenReturn(List.of(evidence1, evidence2));

        // Act & Assert - verify entity JSON fields are returned
        mockMvc.perform(get("/api/evidence"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].fileName").value("evidence1.pdf"))
                .andExpect(jsonPath("$[1].id").value(2))
                .andExpect(jsonPath("$[1].fileName").value("evidence2.pdf"));
    }

    @Test
    @DisplayName("Should retrieve evidence by ID successfully")
    void testGetEvidenceById() throws Exception {
        // Arrange
        Long evidenceId = 1L;
        EvidenceResponseDTO expectedResponse = EvidenceResponseDTO.builder()
                .id(evidenceId)
                .fileName("test-evidence.pdf")
                .fileUrl("/storage/evidence/test-evidence.pdf")
                .description("Test evidence")
                .uploadedAt(OffsetDateTime.now())
                .build();

        when(evidenceService.getEvidenceById(evidenceId))
                .thenReturn(expectedResponse);

        // Act & Assert
        mockMvc.perform(get("/api/evidence/{id}", evidenceId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(evidenceId))
                .andExpect(jsonPath("$.fileName").value("test-evidence.pdf"))
                .andExpect(jsonPath("$.fileUrl").value("/storage/evidence/test-evidence.pdf"))
                .andExpect(jsonPath("$.description").value("Test evidence"));
    }

    @Test
    @DisplayName("Should delete evidence successfully")
    void testDeleteEvidence() throws Exception {
        // Arrange
        Long evidenceId = 1L;
        doNothing().when(evidenceService).deleteEvidence(evidenceId);

        // Act & Assert
        mockMvc.perform(delete("/api/evidence/{id}", evidenceId))
                .andExpect(status().isNoContent());

        // Verify the service method was called
        verify(evidenceService).deleteEvidence(evidenceId);
    }

    @Test
    @DisplayName("Should return 404 when evidence not found")
    void testGetEvidenceByIdNotFound() throws Exception {
        // Arrange
        Long evidenceId = 999L;
        when(evidenceService.getEvidenceById(evidenceId))
                .thenThrow(new com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException(
                        "Evidence not found with id: " + evidenceId
                ));

        // Act & Assert
        mockMvc.perform(get("/api/evidence/{id}", evidenceId))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Should handle file upload with multipart form data")
    void testCreateEvidenceWithMultipartFormData() throws Exception {
        // Arrange
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "document.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "document content".getBytes()
        );

        Long projectControlId = 2L;
        Long organizationId = 1L;

        EvidenceResponseDTO response = EvidenceResponseDTO.builder()
                .id(2L)
                .fileName("document.docx")
                .fileUrl("/storage/evidence/document.docx")
                .description("Word document evidence")
                .uploadedAt(OffsetDateTime.now())
                .build();

        when(evidenceService.createEvidence(any(), eq(projectControlId), eq(organizationId)))
                .thenReturn(response);

        // Act & Assert
        mockMvc.perform(multipart("/api/evidence")
                .file(file)
                .param("projectControlId", projectControlId.toString())
                .param("organizationId", organizationId.toString())
                .contentType(MediaType.MULTIPART_FORM_DATA))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(2))
                .andExpect(jsonPath("$.fileName").value("document.docx"));
    }
}

