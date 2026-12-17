package com.nucleusteq.isms.service;

import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    private String previousUserDir;
    private FileStorageService fileStorageService;

    @BeforeEach
    void setUp() {
        previousUserDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());
        fileStorageService = new FileStorageService();
    }

    @AfterEach
    void restoreUserDir() {
        if (previousUserDir == null) {
            System.clearProperty("user.dir");
        } else {
            System.setProperty("user.dir", previousUserDir);
        }
    }

    @Test
    void acceptsSupportedPolicyDocumentTypes() throws Exception {
        for (String extension : List.of(
                "pdf", "doc", "docx", "xls", "xlsx", "csv", "png", "jpg", "jpeg")) {
            String filename = "policy." + extension;
            MockMultipartFile file = new MockMultipartFile(
                    "file", filename, "application/octet-stream", new byte[] { 1 });

            String savedPath = fileStorageService.savePolicyFile(file);

            assertTrue(savedPath.endsWith("_" + filename), extension);
        }
    }

    @Test
    void rejectsUnsupportedPolicyDocumentTypes() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "policy.exe", "application/octet-stream", new byte[] { 1 });

        assertThrows(
                ResourceNotFoundException.class,
                () -> fileStorageService.savePolicyFile(file));
    }
}
