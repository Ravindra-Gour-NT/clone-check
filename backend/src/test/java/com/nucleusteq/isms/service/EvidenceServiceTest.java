package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.EvidenceResponseDTO;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.*;
import com.nucleusteq.isms.repository.EvidenceRepository;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.ProjectControlRepository;
import com.nucleusteq.isms.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("EvidenceService Tests")
class EvidenceServiceTest {

    @Mock
    private EvidenceRepository evidenceRepository;

    @Mock
    private ProjectControlRepository projectControlRepository;

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private FileStorageService fileStorageService;

    @InjectMocks
    private EvidenceService evidenceService;

    private Evidence evidence;
    private Organization organization;
    private ProjectControl projectControl;
    private User uploadedByUser;
    private MultipartFile mockFile;

    @BeforeEach
    void setUp() {

        // Setup test data
        organization = Organization.builder()
                .id(1L)
                .name("Test Organization")
                .build();

        uploadedByUser = User.builder()
                .userId(1L)
                .email("user@example.com")
                .firstName("John")
                .lastName("Doe")
                .build();

        projectControl = ProjectControl.builder()
                .id(1L)
                .assignedUser(uploadedByUser)
                .build();

        evidence = Evidence.builder()
                .id(1L)
                .fileName("test-evidence.pdf")
                .fileUrl("/storage/evidence/test-evidence.pdf")
                .description("Test evidence document")
                .organization(organization)
                .projectControl(projectControl)
                .uploadedBy(uploadedByUser)
                .uploadedAt(OffsetDateTime.now())
                .build();

        mockFile = new MockMultipartFile(
                "file",
                "test-evidence.pdf",
                "application/pdf",
                "test content".getBytes()
        );
    }

    @Test
    @DisplayName("Should create evidence successfully")
    void testCreateEvidenceSuccess() throws IOException {
        // Arrange
        Long projectControlId = 1L;
        Long organizationId = 1L;

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));
        when(projectControlRepository.findById(projectControlId))
                .thenReturn(Optional.of(projectControl));
        when(userRepository.findById(uploadedByUser.getUserId()))
                .thenReturn(Optional.of(uploadedByUser));
        when(fileStorageService.saveEvidenceFile(mockFile, projectControlId, organizationId))
                .thenReturn("/storage/evidence/test-evidence.pdf");
        when(evidenceRepository.save(any(Evidence.class)))
                .thenReturn(evidence);

        // Act
        EvidenceResponseDTO result = evidenceService.createEvidence(mockFile, projectControlId, organizationId);

        // Assert
        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("test-evidence.pdf", result.getFileName());
        assertEquals("/storage/evidence/test-evidence.pdf", result.getFileUrl());

        // Verify interactions
        verify(organizationRepository).findById(organizationId);
        verify(projectControlRepository).findById(projectControlId);
        verify(userRepository).findById(uploadedByUser.getUserId());
        verify(fileStorageService).saveEvidenceFile(mockFile, projectControlId, organizationId);
        verify(evidenceRepository).save(any(Evidence.class));
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when organization not found during creation")
    void testCreateEvidenceOrganizationNotFound() throws IOException {
        // Arrange
        Long projectControlId = 1L;
        Long organizationId = 999L;

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(ResourceNotFoundException.class, () ->
                evidenceService.createEvidence(mockFile, projectControlId, organizationId)
        );

        verify(organizationRepository).findById(organizationId);
        verify(projectControlRepository, never()).findById(anyLong());
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when project control not found during creation")
    void testCreateEvidenceProjectControlNotFound() throws IOException {
        // Arrange
        Long projectControlId = 999L;
        Long organizationId = 1L;

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));
        when(projectControlRepository.findById(projectControlId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(ResourceNotFoundException.class, () ->
                evidenceService.createEvidence(mockFile, projectControlId, organizationId)
        );

        verify(organizationRepository).findById(organizationId);
        verify(projectControlRepository).findById(projectControlId);
        verify(fileStorageService, never()).saveEvidenceFile(any(), anyLong(), anyLong());
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when user not found during creation")
    void testCreateEvidenceUserNotFound() throws IOException {
        // Arrange
        Long projectControlId = 1L;
        Long organizationId = 1L;

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));
        when(projectControlRepository.findById(projectControlId))
                .thenReturn(Optional.of(projectControl));
        when(userRepository.findById(uploadedByUser.getUserId()))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(ResourceNotFoundException.class, () ->
                evidenceService.createEvidence(mockFile, projectControlId, organizationId)
        );

        verify(organizationRepository).findById(organizationId);
        verify(projectControlRepository).findById(projectControlId);
        verify(userRepository).findById(uploadedByUser.getUserId());
        verify(fileStorageService, never()).saveEvidenceFile(any(), anyLong(), anyLong());
    }

    @Test
    @DisplayName("Should throw IOException when file storage fails")
    void testCreateEvidenceFileStorageFails() throws IOException {
        // Arrange
        Long projectControlId = 1L;
        Long organizationId = 1L;

        when(organizationRepository.findById(organizationId))
                .thenReturn(Optional.of(organization));
        when(projectControlRepository.findById(projectControlId))
                .thenReturn(Optional.of(projectControl));
        when(userRepository.findById(uploadedByUser.getUserId()))
                .thenReturn(Optional.of(uploadedByUser));
        when(fileStorageService.saveEvidenceFile(mockFile, projectControlId, organizationId))
                .thenThrow(new IOException("Failed to save file"));

        // Act & Assert
        assertThrows(IOException.class, () ->
                evidenceService.createEvidence(mockFile, projectControlId, organizationId)
        );

        verify(evidenceRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should retrieve all evidence successfully")
    void testGetAllEvidenceSuccess() {
        // Arrange
        Evidence evidence2 = Evidence.builder()
                .id(2L)
                .fileName("evidence2.pdf")
                .fileUrl("/storage/evidence/evidence2.pdf")
                .description("Second evidence")
                .uploadedAt(OffsetDateTime.now())
                .build();

        List<Evidence> evidenceList = List.of(evidence, evidence2);
        when(evidenceRepository.findAll()).thenReturn(evidenceList);

        // Act
        List<Evidence> result = evidenceService.getAllEvidence();

        // Assert
        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals("test-evidence.pdf", result.get(0).getFileName());
        assertEquals("evidence2.pdf", result.get(1).getFileName());

        verify(evidenceRepository).findAll();
    }

    @Test
    @DisplayName("Should return empty list when no evidence exists")
    void testGetAllEvidenceEmpty() {
        // Arrange
        when(evidenceRepository.findAll()).thenReturn(List.of());

        // Act
        List<Evidence> result = evidenceService.getAllEvidence();

        // Assert
        assertNotNull(result);
        assertTrue(result.isEmpty());

        verify(evidenceRepository).findAll();
    }

    @Test
    @DisplayName("Should retrieve evidence by ID successfully")
    void testGetEvidenceByIdSuccess() {
        // Arrange
        Long evidenceId = 1L;
        when(evidenceRepository.findById(evidenceId)).thenReturn(Optional.of(evidence));

        // Act
        EvidenceResponseDTO result = evidenceService.getEvidenceById(evidenceId);

        // Assert
        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("test-evidence.pdf", result.getFileName());
        assertEquals("/storage/evidence/test-evidence.pdf", result.getFileUrl());
        assertEquals("Test evidence document", result.getDescription());

        verify(evidenceRepository).findById(evidenceId);
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when evidence not found by ID")
    void testGetEvidenceByIdNotFound() {
        // Arrange
        Long evidenceId = 999L;
        when(evidenceRepository.findById(evidenceId)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class, () ->
                evidenceService.getEvidenceById(evidenceId)
        );

        assertTrue(exception.getMessage().contains("Evidence not found"));
        verify(evidenceRepository).findById(evidenceId);
    }

    @Test
    @DisplayName("Should delete evidence successfully")
    void testDeleteEvidenceSuccess() {
        // Arrange
        Long evidenceId = 1L;
        when(evidenceRepository.findById(evidenceId)).thenReturn(Optional.of(evidence));
        doNothing().when(evidenceRepository).delete(evidence);

        // Act
        assertDoesNotThrow(() -> evidenceService.deleteEvidence(evidenceId));

        // Assert
        verify(evidenceRepository).findById(evidenceId);
        verify(evidenceRepository).delete(evidence);
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when deleting non-existent evidence")
    void testDeleteEvidenceNotFound() {
        // Arrange
        Long evidenceId = 999L;
        when(evidenceRepository.findById(evidenceId)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class, () ->
                evidenceService.deleteEvidence(evidenceId)
        );

        assertTrue(exception.getMessage().contains("Evidence not found"));
        verify(evidenceRepository).findById(evidenceId);
        verify(evidenceRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Should map Evidence entity to EvidenceResponseDTO correctly")
    void testEvidenceMappingToDtoCorrectly() {
        // Arrange
        when(evidenceRepository.findById(1L)).thenReturn(Optional.of(evidence));

        // Act
        EvidenceResponseDTO dto = evidenceService.getEvidenceById(1L);

        // Assert
        assertNotNull(dto);
        assertEquals(evidence.getId(), dto.getId());
        assertEquals(evidence.getFileName(), dto.getFileName());
        assertEquals(evidence.getFileUrl(), dto.getFileUrl());
        assertEquals(evidence.getDescription(), dto.getDescription());
        assertEquals(evidence.getUploadedAt(), dto.getUploadedAt());
    }

    @Test
    @DisplayName("Should handle multiple evidence retrieval with different file types")
    void testGetAllEvidenceDifferentFileTypes() {
        // Arrange
        Evidence jpgEvidence = Evidence.builder()
                .id(2L)
                .fileName("screenshot.jpg")
                .fileUrl("/storage/evidence/screenshot.jpg")
                .description("Screenshot evidence")
                .uploadedAt(OffsetDateTime.now())
                .build();

        Evidence docxEvidence = Evidence.builder()
                .id(3L)
                .fileName("report.docx")
                .fileUrl("/storage/evidence/report.docx")
                .description("Word document evidence")
                .uploadedAt(OffsetDateTime.now())
                .build();

        List<Evidence> evidenceList = List.of(evidence, jpgEvidence, docxEvidence);
        when(evidenceRepository.findAll()).thenReturn(evidenceList);

        // Act
        List<Evidence> result = evidenceService.getAllEvidence();

        // Assert
        assertEquals(3, result.size());
        assertEquals("test-evidence.pdf", result.get(0).getFileName());
        assertEquals("screenshot.jpg", result.get(1).getFileName());
        assertEquals("report.docx", result.get(2).getFileName());
    }
}

